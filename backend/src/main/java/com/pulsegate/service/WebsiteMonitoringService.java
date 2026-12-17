package com.pulsegate.service;
import com.pulsegate.model.*;
import com.pulsegate.repository.*;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

@Service @RequiredArgsConstructor
public class WebsiteMonitoringService {
 private final ProjectRepository projects;
 private final WebsiteCheckRepository checks;
 private final DoctorAlertRepository alerts;
 @Value("${pulsegate.monitor.enabled:true}") private boolean enabled;
 private final ExecutorService workers=Executors.newFixedThreadPool(4,r->{Thread t=new Thread(r,"website-health");t.setDaemon(true);return t;});
 private final Set<String> activeHosts=ConcurrentHashMap.newKeySet();
 private final Map<String,Instant> lastHost= new ConcurrentHashMap<>();
 private static final Set<String> GOOD=Set.of("ONLINE","REDIRECT");
 private static final Set<String> MEASURED=Set.of("ONLINE","REDIRECT","HTTP_ERROR","TLS_ERROR","UNREACHABLE");
 @Scheduled(fixedDelay=5000,initialDelay=1000,scheduler="websiteMonitorScheduler")
 public void schedule(){
  if(!enabled)return;
  Instant now=Instant.now(); lastHost.entrySet().removeIf(e->e.getValue().isBefore(now.minusSeconds(120)));
  // Oldest check first; never queue unbounded work. Shared destinations are capped at one probe/minute.
  var grouped=new LinkedHashMap<String,List<Project>>();
  var due=new ArrayList<Project>(); var last=new HashMap<UUID,Instant>();
  for(Project p:projects.findAll()){
   Instant prev=checks.findFirstByProjectIdOrderByCheckedAtDesc(p.getId()).map(WebsiteCheck::getCheckedAt).orElse(Instant.EPOCH);
   if(!prev.isAfter(now.minusSeconds(60))){due.add(p);last.put(p.getId(),prev);}
  }
  due.sort(Comparator.comparing(p->last.get(p.getId())));
  for(Project p:due)grouped.computeIfAbsent(p.getTargetUrl(), k->new ArrayList<>()).add(p);
  for(var group:grouped.entrySet()){
   if(activeHosts.size()>=4)break;
   String host;try{host=PublicHealthProbe.host(group.getKey());}catch(IllegalArgumentException e){continue;}
   if(lastHost.getOrDefault(host,Instant.EPOCH).isAfter(now.minusSeconds(60))||!activeHosts.add(host))continue;
   lastHost.put(host,now);
   workers.submit(()->{try{
    var result=PublicHealthProbe.probe(group.getKey());Instant at=Instant.now();
    for(Project p:group.getValue())try{record(p,result,at);}catch(Exception e){org.slf4j.LoggerFactory.getLogger(getClass()).warn("Website check storage failed for {}",p.getId(),e);}
   }finally{activeHosts.remove(host);}});
  }
 }
 private void record(Project p,PublicHealthProbe.Result r,Instant at){
  checks.save(WebsiteCheck.builder().projectId(p.getId()).checkedAt(at).status(r.status()).httpStatus(r.httpStatus()).latencyMs(r.latencyMs()).sslExpiresAt(r.sslExpiresAt()).detail(r.detail()).build());
  boolean good=GOOD.contains(r.status());
  boolean failed=MEASURED.contains(r.status())&&!good;
  alert(p,"HEALTH_UNAVAILABLE",failed,good,"CRITICAL","Website health check failed",r.status()+": "+r.detail()+(r.httpStatus()==null?"":" (HTTP "+r.httpStatus()+")"));
  boolean slow=good&&r.latencyMs()!=null&&r.latencyMs()>1200;
  alert(p,"HEALTH_LATENCY",slow,good&&!slow,"WARNING","Website health check is slow","HTTPS HEAD response took "+r.latencyMs()+" ms; inspect network, hosting and application timing.");
  if(r.sslExpiresAt()!=null)alert(p,"HEALTH_SSL_EXPIRY",r.sslExpiresAt().isBefore(at.plus(14,java.time.temporal.ChronoUnit.DAYS)),!r.sslExpiresAt().isBefore(at.plus(14,java.time.temporal.ChronoUnit.DAYS)),"WARNING","TLS certificate expires soon","Certificate expiry: "+r.sslExpiresAt());
 }
 private void alert(Project p,String type,boolean trigger,boolean recovered,String severity,String title,String description){
  var existing=alerts.findByProjectIdOrderByCreatedAtDesc(p.getId()).stream().filter(a->type.equals(a.getAlertType())&&"ACTIVE".equals(a.getStatus())).toList();
  if(trigger&&existing.isEmpty())alerts.save(DoctorAlert.builder().project(p).endpoint("Website health probe").alertType(type).severity(severity).title(title).description(description).realTraffic(false).build());
  if(recovered)for(var a:existing){a.setStatus("RESOLVED");alerts.save(a);}
 }
 public Map<String,Object> overview(UUID id){
  var recent=checks.findTop120ByProjectIdOrderByCheckedAtDesc(id); Instant since=Instant.now().minusSeconds(86400);
  long total=checks.countByProjectIdAndCheckedAtAfterAndStatusIn(id,since,MEASURED), good=checks.countByProjectIdAndCheckedAtAfterAndStatusIn(id,since,GOOD);
  Map<String,Object> out=new LinkedHashMap<>();out.put("enabled",enabled);out.put("latest",recent.isEmpty()?null:recent.get(0));out.put("checks",recent);out.put("measured24h",total);out.put("uptime24h",total==0?null:Math.round(10000.0*good/total)/100.0);out.put("intervalSeconds",60);return out;
 }
 @Scheduled(fixedDelay=3600000,initialDelay=3600000,scheduler="websiteMonitorScheduler") public void prune(){checks.prune(Instant.now().minus(7,java.time.temporal.ChronoUnit.DAYS));}
 @PreDestroy public void stop(){workers.shutdownNow();}
}
