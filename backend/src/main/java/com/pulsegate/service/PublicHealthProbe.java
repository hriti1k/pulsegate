package com.pulsegate.service;

import javax.net.ssl.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;

/** Read-only, bounded HTTPS HEAD probe. DNS is resolved once and the TLS socket is pinned to a checked public IP. */
public final class PublicHealthProbe {
    private PublicHealthProbe() {}
    private static final ScheduledExecutorService DEADLINES = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "health-probe-deadline"); t.setDaemon(true); return t;
    });
    public record Result(String status, Integer httpStatus, Long latencyMs, Instant sslExpiresAt, String detail) {}

    public static URI parse(String raw) {
        if (raw == null || raw.length() > 255) throw new IllegalArgumentException("Use a public HTTPS URL (max 255 characters)");
        URI uri = URI.create(raw.trim());
        String host = uri.getHost();
        if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null || uri.getUserInfo() != null || uri.getFragment() != null || uri.getRawQuery() != null || (uri.getPort() != -1 && uri.getPort() != 443)) throw new IllegalArgumentException("Use a public HTTPS URL without credentials, query or fragment");
        host = host.toLowerCase(Locale.ROOT);
        if (!host.matches("(?=.{1,253}$)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z][a-z0-9-]{0,62}") || host.endsWith(".local") || host.endsWith(".localhost") || host.endsWith(".internal") || host.endsWith(".test") || host.endsWith(".invalid") || host.endsWith(".onion") || host.endsWith(".home") || host.endsWith(".lan") || host.endsWith(".arpa")) throw new IllegalArgumentException("Use a public DNS hostname");
        return uri;
    }
    public static String host(String raw) { return parse(raw).getHost().toLowerCase(Locale.ROOT); }
    public static boolean isPublic(InetAddress ip) {
        if (ip.isAnyLocalAddress() || ip.isLoopbackAddress() || ip.isLinkLocalAddress() || ip.isSiteLocalAddress() || ip.isMulticastAddress()) return false;
        byte[] b = ip.getAddress(); int a=b[0]&255, c=b[1]&255, d=b[2]&255;
        if (b.length == 4) return !(a==0 || a==10 || a==127 || a>=224 || (a==100 && c>=64 && c<=127) || (a==169 && c==254) || (a==172 && c>=16 && c<=31) || (a==192 && (c==0 || c==168 || (c==88 && d==99))) || (a==198 && (c==18 || c==19 || (c==51 && d==100))) || (a==203 && c==0 && d==113));
        // Global unicast only; reject transition and special-purpose prefixes.
        return (a&0xe0)==0x20 && !(a==0x20 && c==0x02) && !(a==0x20 && c==0x01 && d<=1) && !(a==0x20 && c==0x01 && d==0x0d && (b[3]&255)==0xb8) && !(a==0x3f && c==0xff);
    }
    public static InetAddress[] resolvePublic(String host) throws UnknownHostException {
        InetAddress[] ips = InetAddress.getAllByName(host);
        return selectPublicAddresses(ips);
    }
    /** Discard only well-known NAT64 aliases with a matching, validated IPv4 answer.
     * Never connect to a translation address, and reject all other restricted results. */
    public static InetAddress[] selectPublicAddresses(InetAddress[] ips) {
        Set<InetAddress> publicV4 = new HashSet<>();
        for (InetAddress ip : ips) if (ip instanceof Inet4Address && isPublic(ip)) publicV4.add(ip);
        List<InetAddress> checked = new ArrayList<>();
        for (InetAddress ip : ips) {
            if (isPublic(ip)) { checked.add(ip); continue; }
            byte[] b = ip.getAddress();
            boolean nat64 = b.length == 16 && b[0] == 0 && (b[1]&255) == 0x64 && (b[2]&255) == 0xff && (b[3]&255) == 0x9b;
            if (nat64) for (int i=4;i<12;i++) if (b[i]!=0) { nat64=false; break; }
            if (nat64) {
                try {
                    InetAddress mapped = InetAddress.getByAddress(Arrays.copyOfRange(b,12,16));
                    if (publicV4.contains(mapped)) continue;
                } catch (UnknownHostException impossible) { throw new IllegalStateException(impossible); }
            }
            throw new SecurityException("DNS resolved to a restricted address");
        }
        if (checked.isEmpty()) throw new SecurityException("No validated public address");
        return checked.toArray(InetAddress[]::new);
    }
    public static String classify(int code) {
        if (code>=200 && code<300) return "ONLINE";
        if (code>=300 && code<400) return "REDIRECT";
        if (code==405 || code==501) return "UNSUPPORTED";
        return "HTTP_ERROR";
    }
    public static int readStatus(InputStream input) throws IOException {
        ByteArrayOutputStream line = new ByteArrayOutputStream();
        for(int i=0;i<4096;i++) {
            int v=input.read(); if(v<0) throw new EOFException();
            if(v=='\n') {
                String s=line.toString(StandardCharsets.US_ASCII).trim();
                if(!s.matches("HTTP/1\\.[01] [1-5][0-9]{2}(?: .*)?")) throw new IOException("Invalid HTTP response");
                return Integer.parseInt(s.substring(9,12));
            }
            line.write(v);
        }
        throw new IOException("HTTP status line too long");
    }
    public static Result probe(String raw) {
        long start=System.nanoTime(); Instant expiry=null;
        try {
            URI uri=parse(raw); String host=uri.getHost().toLowerCase(Locale.ROOT);
            InetAddress[] addresses=resolvePublic(host);
            InetAddress ip=Arrays.stream(addresses).filter(x->x instanceof Inet4Address).findFirst().orElse(addresses[0]);
            try(Socket tcp=new Socket()) {
                var timeout=DEADLINES.schedule(()->{try{tcp.close();}catch(IOException ignored){}}, 10, TimeUnit.SECONDS);
                try {
                    tcp.connect(new InetSocketAddress(ip,443),4000); tcp.setSoTimeout(5000);
                    try(SSLSocket tls=(SSLSocket)((SSLSocketFactory)SSLSocketFactory.getDefault()).createSocket(tcp,host,443,true)) {
                        SSLParameters params=tls.getSSLParameters(); params.setEndpointIdentificationAlgorithm("HTTPS"); params.setServerNames(List.of(new SNIHostName(host))); tls.setSSLParameters(params);
                        tls.setSoTimeout(5000); tls.startHandshake();
                        expiry=((X509Certificate)tls.getSession().getPeerCertificates()[0]).getNotAfter().toInstant();
                        String path=URI.create(uri.toASCIIString()).getRawPath(); if(path==null||path.isEmpty())path="/";
                        // No cookies, credentials, body, proxy forwarding, or redirects.
                        tls.getOutputStream().write(("HEAD "+path+" HTTP/1.1\r\nHost: "+host+"\r\nUser-Agent: PulseGate-Health/1.0\r\nAccept: */*\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                        tls.getOutputStream().flush();
                        int code=readStatus(tls.getInputStream());
                        if(code<200) throw new IOException("Informational status not supported");
                        return new Result(classify(code),code,elapsed(start),expiry,code>=300&&code<400?"Redirect received; destination not followed":"HTTPS HEAD response");
                    }
                } finally {timeout.cancel(false);}
            }
        } catch(SecurityException|IllegalArgumentException e) {return new Result("BLOCKED",null,null,null,"Invalid or restricted public destination");}
        catch(SSLException e) {return new Result("TLS_ERROR",null,elapsed(start),expiry,"TLS validation or handshake failed");}
        catch(UnknownHostException e) {return new Result("UNREACHABLE",null,elapsed(start),null,"DNS lookup failed");}
        catch(Exception e) {return new Result("UNREACHABLE",null,elapsed(start),expiry,"Connection, timeout or HTTP protocol failure");}
    }
    private static long elapsed(long start){return Math.max(1,TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start));}
}
