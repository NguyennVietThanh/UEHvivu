package vn.uehvivu.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import vn.uehvivu.service.Problem;

@RestController
@RequestMapping("/api/v1")
public class ChatController {
 private static final org.slf4j.Logger log=org.slf4j.LoggerFactory.getLogger(ChatController.class);
 private final JdbcTemplate db;
 private final vn.uehvivu.service.AdminLog adminLog;
 public ChatController(JdbcTemplate db,vn.uehvivu.service.AdminLog adminLog){this.db=db;this.adminLog=adminLog;}
 public record MessageInput(@NotBlank @Size(max=2000) String body,@NotNull UUID requestKey){}
 public record Message(long id,String body,boolean fromAdmin,String createdAt){}
 public record ThreadInfo(String email,String lastAt,int waiting){}
 /** Last message id the customer cleared from their own view (0 = nothing hidden); staff always see everything. */
 private long hiddenThrough(String email){return db.queryForList("SELECT cleared_through FROM chat_clears WHERE customer_email=?",Long.class,email).stream().findFirst().orElse(0L);}
 private List<Message> messages(String email,long after,long before,long hidden){
  if(after<0||before<0)throw new Problem(400,"Mốc tin nhắn không hợp lệ.");
  String order=after>0?"ASC":"DESC";
  var rows=db.query("SELECT TOP 100 id,body,from_admin,created_at FROM chat_messages WHERE customer_email=? AND id>? AND id<? ORDER BY id "+order,
   (rs,n)->new Message(rs.getLong(1),rs.getString(2),rs.getBoolean(3),rs.getTimestamp(4).toLocalDateTime().atOffset(ZoneOffset.UTC).toString()),email,Math.max(after,hidden),before==0?Long.MAX_VALUE:before);
  if(after==0)Collections.reverse(rows);
  return rows;
 }
 private Map<String,Boolean> send(String customer,String sender,boolean admin,MessageInput in){
  var existing=db.queryForList("SELECT sender_email,customer_email FROM chat_messages WHERE request_key=?",in.requestKey().toString());
  if(!existing.isEmpty()){
   var row=existing.getFirst();
   if(!sender.equals(row.get("sender_email"))||!customer.equals(row.get("customer_email")))throw new Problem(409,"Mã gửi không hợp lệ, hãy thử lại.");
   return Map.of("sent",true);
  }
  if(db.queryForObject("SELECT COUNT(*) FROM chat_messages WHERE sender_email=? AND created_at>?",Integer.class,sender,LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1))>=15)throw new Problem(429,"Bạn gửi quá nhanh. Vui lòng chờ một phút.");
  try{db.update("INSERT INTO chat_messages(customer_email,sender_email,from_admin,body,request_key,created_at) VALUES(?,?,?,?,?,?)",customer,sender,admin,in.body().trim(),in.requestKey().toString(),LocalDateTime.now(ZoneOffset.UTC));}
  catch(org.springframework.dao.DuplicateKeyException ex){throw new Problem(409,"Tin nhắn đang được xử lý. Vui lòng tải lại cuộc trò chuyện.");}
  return Map.of("sent",true);
 }
 @GetMapping("/account/chat")
 public List<Message> mine(Principal p,@RequestParam(defaultValue="0") long after,@RequestParam(defaultValue="0") long before){return messages(p.getName(),after,before,hiddenThrough(p.getName()));}
 @GetMapping("/account/chat/state")
 public Map<String,Boolean> myState(Principal p,@RequestParam long cursor){return state(p.getName(),cursor,hiddenThrough(p.getName()));}
 @GetMapping("/admin/chat/state")
 public Map<String,Boolean> adminState(@RequestParam String email,@RequestParam long cursor){return state(email,cursor,0);}
 private Map<String,Boolean> state(String email,long cursor,long hidden){return Map.of("reset",cursor<=hidden||db.queryForObject("SELECT COUNT(*) FROM chat_messages WHERE customer_email=? AND id=?",Integer.class,email,cursor)==0);}
 @DeleteMapping("/account/chat")
 public Map<String,Integer> hideMine(Principal p){
  String email=p.getName();long hidden=hiddenThrough(email);
  Long through=db.queryForObject("SELECT MAX(id) FROM chat_messages WHERE customer_email=?",Long.class,email);
  if(through==null||through<=hidden)return Map.of("hidden",0);
  int count=db.queryForObject("SELECT COUNT(*) FROM chat_messages WHERE customer_email=? AND id>? AND id<=?",Integer.class,email,hidden,through);
  var now=LocalDateTime.now(ZoneOffset.UTC);
  // The mark only moves forward, so a slower concurrent clear can never bring hidden messages back.
  String raise="UPDATE chat_clears SET cleared_through=?,cleared_at=? WHERE customer_email=? AND cleared_through<?";
  if(db.update(raise,through,now,email,through)==0&&hidden==0)
   try{db.update("INSERT INTO chat_clears(customer_email,cleared_through,cleared_at) VALUES(?,?,?)",email,through,now);}
   catch(org.springframework.dao.DuplicateKeyException ex){db.update(raise,through,now,email,through);}
  return Map.of("hidden",count);
 }
 @DeleteMapping("/admin/chat/messages")
 public Map<String,Integer> deleteConversation(Principal p,@RequestParam String email){
  if(email.isBlank()||email.length()>254)throw new Problem(400,"Khách hàng không hợp lệ.");
  int deleted=db.update("DELETE FROM chat_messages WHERE customer_email=?",email);
  db.update("DELETE FROM chat_clears WHERE customer_email=?",email);
  log.info("Admin {} deleted the chat with {} ({} messages)",p.getName(),email,deleted);
  if(deleted>0)adminLog.record(p.getName(),"CHAT","Xóa vĩnh viễn cuộc trò chuyện với "+email+" ("+deleted+" tin nhắn)",null);
  return Map.of("deleted",deleted);
 }
 @PostMapping("/account/chat")
 public Map<String,Boolean> sendMine(Principal p,@Valid @RequestBody MessageInput in){return send(p.getName(),p.getName(),false,in);}
 @GetMapping("/admin/chat")
 public List<ThreadInfo> inbox(){return db.query("SELECT TOP 100 t.customer_email,t.last_at,(SELECT COUNT(*) FROM chat_messages c WHERE c.customer_email=t.customer_email AND c.from_admin=0 AND c.id>t.last_reply) AS waiting FROM (SELECT customer_email,MAX(created_at) AS last_at,MAX(id) AS last_id,MAX(CASE WHEN from_admin=1 THEN id ELSE 0 END) AS last_reply FROM chat_messages GROUP BY customer_email) t ORDER BY t.last_id DESC",(rs,n)->new ThreadInfo(rs.getString(1),rs.getTimestamp(2).toLocalDateTime().atOffset(ZoneOffset.UTC).toString(),rs.getInt(3)));}
 @GetMapping("/admin/chat/messages")
 public List<Message> customer(@RequestParam String email,@RequestParam(defaultValue="0") long after,@RequestParam(defaultValue="0") long before){return messages(email,after,before,0);}
 @PostMapping("/admin/chat/messages")
 public Map<String,Boolean> reply(Principal p,@RequestParam String email,@Valid @RequestBody MessageInput in){
  if(db.queryForObject("SELECT COUNT(*) FROM chat_messages WHERE customer_email=?",Integer.class,email)==0)throw new Problem(404,"Không có cuộc trò chuyện.");
  return send(email,p.getName(),true,in);
 }
}
