package com.pulsegate.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.net.URI;
import java.net.InetAddress;
import java.net.http.*;
import java.time.Duration;
import java.util.Arrays;
import java.util.Locale;
import java.io.InputStream;

/** Hosted demo uses only operator-approved HTTPS hosts; redirects are never followed. */
@Service
public class OutboundClient {
    @Value("${pulsegate.outbound.hosts}") private String allowedHosts;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER).build();
    public boolean isApprovedHost(String raw) {
        try { String host = URI.create(raw).getHost(); return host != null && Arrays.stream(allowedHosts.split(",")).map(String::trim).anyMatch(host::equalsIgnoreCase); } catch (Exception e) { return false; }
    }
    public URI validate(String raw) {
        try {
            URI uri = URI.create(raw);
            String host = uri.getHost();
            if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null || uri.getUserInfo() != null || uri.getFragment() != null || (uri.getPort() != -1 && uri.getPort() != 443)) throw new IllegalArgumentException();
            if (Arrays.stream(allowedHosts.split(",")).map(String::trim).map(v -> v.toLowerCase(Locale.ROOT)).noneMatch(host.toLowerCase(Locale.ROOT)::equals)) throw new IllegalArgumentException();
            for (InetAddress ip : InetAddress.getAllByName(host)) {
                byte[] bytes = ip.getAddress();
                if (ip.isAnyLocalAddress() || ip.isLoopbackAddress() || ip.isLinkLocalAddress() || ip.isSiteLocalAddress() || ip.isMulticastAddress() || (bytes.length == 16 && (bytes[0] & 0xfe) == 0xfc) || (bytes.length == 4 && (bytes[0]&255)==100 && (bytes[1]&192)==64)) throw new IllegalArgumentException();
            }
            return uri;
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only approved public HTTPS hosts are allowed");
        }
    }
    public record Result(int status, String contentType, byte[] body) {}
    public Result request(String url, String method, byte[] body, String contentType, String accept) throws Exception {
        if (body != null && body.length > 1_000_000) throw new IllegalArgumentException("Request too large");
        var builder = HttpRequest.newBuilder(validate(url)).timeout(Duration.ofSeconds(12))
                .method(method, body == null || body.length == 0 ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(body));
        if (contentType != null) builder.header("Content-Type", contentType);
        if (accept != null) builder.header("Accept", accept);
        var res = client.send(builder.build(), HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream in = res.body()) {
            byte[] data = in.readNBytes(1_000_001);
            if (data.length > 1_000_000) throw new IllegalArgumentException("Response too large");
            return new Result(res.statusCode(), res.headers().firstValue("content-type").orElse("application/octet-stream"), data);
        }
    }
}
