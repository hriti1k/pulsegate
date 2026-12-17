import com.pulsegate.service.PublicHealthProbe;
import java.net.InetAddress;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
public class PublicHealthProbeTest {
 static int count;
 static void expect(boolean ok,String msg){if(!ok)throw new AssertionError(msg);count++;}
 static void reject(String url){try{PublicHealthProbe.parse(url);throw new AssertionError("Accepted "+url);}catch(IllegalArgumentException expected){count++;}}
 public static void main(String[] args)throws Exception{
  for(String s:new String[]{"http://example.com","https://localhost","https://127.0.0.1","https://[::1]","https://a.internal","https://a.local","https://example.com:444","https://user@example.com","https://example.com/?secret=x","https://example.com/#x","https://example.com/\r\nHost:evil"})reject(s);
  expect(PublicHealthProbe.host("https://Sub.Example.com/path").equals("sub.example.com"),"host");
  for(String ip:new String[]{"0.0.0.0","10.0.0.1","127.0.0.1","169.254.169.254","100.64.0.1","172.16.0.1","192.168.1.1","192.0.2.1","198.18.0.1","198.51.100.1","203.0.113.1","224.0.0.1","240.0.0.1","::1","fc00::1","fe80::1","2001:db8::1","2002:7f00:1::1","64:ff9b::7f00:1","::ffff:127.0.0.1"})expect(!PublicHealthProbe.isPublic(InetAddress.getByName(ip)),"restricted "+ip);
  expect(PublicHealthProbe.isPublic(InetAddress.getByName("8.8.8.8")),"public IPv4");
  expect(PublicHealthProbe.isPublic(InetAddress.getByName("2606:4700::1111")),"public IPv6");
  for(int c:new int[]{200,204,301,404,405,429,500,501}){String expected=c<300?"ONLINE":c<400?"REDIRECT":c==405||c==501?"UNSUPPORTED":"HTTP_ERROR";expect(PublicHealthProbe.classify(c).equals(expected),"classify "+c);expect(PublicHealthProbe.readStatus(new ByteArrayInputStream(("HTTP/1.1 "+c+" Example\r\n").getBytes(StandardCharsets.US_ASCII)))==c,"parse status");}
  try{PublicHealthProbe.readStatus(new ByteArrayInputStream("nonsense\n".getBytes(StandardCharsets.US_ASCII)));throw new AssertionError("invalid HTTP accepted");}catch(java.io.IOException expected){count++;}
  expect(PublicHealthProbe.probe("https://127.0.0.1").status().equals("BLOCKED"),"blocked before network");
  System.out.println(count+" offline probe assertions passed");
 }
}
