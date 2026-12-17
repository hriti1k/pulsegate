package com.pulsegate.service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.Set;
public final class HealingSettings {
 private HealingSettings(){}
 public static String mode(String s){if(!Set.of("SUGGEST","APPROVAL","AUTO").contains(s))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid fixing mode");return s;}
 public static String repository(String s){if(s==null||s.isBlank())return null; s=s.trim();if(!s.matches("[A-Za-z0-9_-]{1,100}/[A-Za-z0-9_.-]{1,100}")||s.endsWith("/." )||s.endsWith("/.."))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Use owner/repo");return s;}
}
