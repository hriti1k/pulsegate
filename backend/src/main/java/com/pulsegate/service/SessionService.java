package com.pulsegate.service;
import com.pulsegate.model.*;
import com.pulsegate.repository.*;
import com.pulsegate.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
@Service @RequiredArgsConstructor
public class SessionService {
 private final LoginSessionRepository sessions;
 private final UserRepository users;
 private final JwtUtil jwt;
 private final SecureRandom random = new SecureRandom();
 private String hash(String raw) { try {return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));} catch(Exception e){throw new IllegalStateException(e);} }
 private Map<String,String> issue(User u, LoginSession s) {
  byte[] bytes=new byte[32]; random.nextBytes(bytes);
  String refresh=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  s.setRefreshHash(hash(refresh)); s.setExpiresAt(Instant.now().plusSeconds(90L*86400)); sessions.save(s);
  return Map.of("token",jwt.generateToken(u.getEmail(),s.getId()),"refreshToken",refresh,"email",u.getEmail(),"fullName",u.getFullName());
 }
 @Transactional public Map<String,String> create(User u){return issue(u,LoginSession.builder().id(UUID.randomUUID()).email(u.getEmail()).build());}
 @Transactional public synchronized Optional<Map<String,String>> refresh(String raw){
  if(raw==null || raw.length()>200)return Optional.empty();
  return sessions.findByRefreshHash(hash(raw)).filter(s->s.getExpiresAt().isAfter(Instant.now())).flatMap(s->users.findByEmail(s.getEmail()).map(u->{ s.setExpiresAt(Instant.now().plusSeconds(90L*86400)); sessions.save(s); return Map.of("token",jwt.generateToken(u.getEmail(),s.getId()),"refreshToken",raw,"email",u.getEmail(),"fullName",u.getFullName()); }));
 }
 @Transactional public void revoke(String raw){if(raw!=null && raw.length()<=200)sessions.findByRefreshHash(hash(raw)).ifPresent(sessions::delete);}
 public boolean valid(UUID id,String email){return id!=null && sessions.findById(id).filter(s->s.getEmail().equals(email)&&s.getExpiresAt().isAfter(Instant.now())).isPresent();}
}
