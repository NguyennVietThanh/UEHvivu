package vn.uehvivu.service;

import jakarta.servlet.http.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Session-scoped access grants and small in-memory limits for guest checkout and lookup. */
@Component
public class GuestBookingAccess {
  private static final String SESSION_KEY = GuestBookingAccess.class.getName() + ".ids";
  private final Map<String,List<Instant>> attempts = new ConcurrentHashMap<>();

  public void checkCreate(HttpServletRequest request) { check(request,"create",5,Duration.ofMinutes(30)); }
  public void checkLookup(HttpServletRequest request) { check(request,"lookup",20,Duration.ofMinutes(15)); }

  private void check(HttpServletRequest request,String action,int limit,Duration window){
    var now=Instant.now();
    var key=action+":"+request.getRemoteAddr();
    var recent=attempts.compute(key,(k,list)->{
      var kept=list==null?new ArrayList<Instant>():new ArrayList<>(list.stream().filter(t->t.isAfter(now.minus(window))).toList());
      kept.add(now);return kept;
    });
    if(recent.size()>limit)throw new Problem(429,"Bạn thao tác quá nhiều lần. Vui lòng thử lại sau ít phút.");
  }

  /** Forgets addresses with no attempt inside the longest window (30 minutes), so the map does not grow forever. */
  @Scheduled(fixedDelay=600000)
  public void forgetOldAttempts(){ forgetAttemptsBefore(Instant.now().minus(Duration.ofMinutes(30))); }

  void forgetAttemptsBefore(Instant cutoff){
    for(var key:attempts.keySet())
      attempts.computeIfPresent(key,(k,list)->list.stream().anyMatch(t->t.isAfter(cutoff))?list:null);
  }

  int trackedAddresses(){ return attempts.size(); }

  @SuppressWarnings("unchecked")
  public void grant(HttpSession session,Long bookingId,String accessCode){
    var grants=(Map<Long,String>)session.getAttribute(SESSION_KEY);
    if(grants==null)grants=new HashMap<>();
    grants.put(bookingId,Objects.toString(accessCode,""));
    session.setAttribute(SESSION_KEY,grants);
  }

  @SuppressWarnings("unchecked")
  public boolean allowed(HttpSession session,Long bookingId){
    var grants=(Map<Long,String>)session.getAttribute(SESSION_KEY);
    return grants!=null&&grants.containsKey(bookingId);
  }

  @SuppressWarnings("unchecked")
  public String accessCode(HttpSession session,Long bookingId){
    var grants=(Map<Long,String>)session.getAttribute(SESSION_KEY);
    return grants==null?"":Objects.toString(grants.get(bookingId),"");
  }

  @SuppressWarnings("unchecked")
  public Set<Long> verifiedIds(HttpSession session){
    var grants=(Map<Long,String>)session.getAttribute(SESSION_KEY);
    return grants==null?Set.of():Set.copyOf(grants.keySet());
  }

  @SuppressWarnings("unchecked")
  public void revoke(HttpSession session,Collection<Long> bookingIds){
    var grants=(Map<Long,String>)session.getAttribute(SESSION_KEY);
    if(grants==null)return;
    bookingIds.forEach(grants::remove);
    session.setAttribute(SESSION_KEY,grants);
  }

  public void require(HttpSession session,Long bookingId){
    if(!allowed(session,bookingId))throw new Problem(404,"Không tìm thấy đơn");
  }
}
