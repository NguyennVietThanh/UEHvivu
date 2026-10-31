package vn.uehvivu;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@org.springframework.test.context.TestExecutionListeners(listeners=org.springframework.test.context.support.DependencyInjectionTestExecutionListener.class,mergeMode=org.springframework.test.context.TestExecutionListeners.MergeMode.REPLACE_DEFAULTS)
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class ChatIntegrationTest {
 @Autowired MockMvc mvc;
 String payload(String text){return "{\"body\":\""+text+"\",\"requestKey\":\""+java.util.UUID.randomUUID()+"\"}";}
 @Test void conversationIsPrivatePersistentAndAdminCanReply() throws Exception {
  String email="chat-"+java.util.UUID.randomUUID()+"@test.vn",body=payload("Xin hỗ trợ đặt tour");
  mvc.perform(get("/api/v1/account/chat")).andExpect(status().isUnauthorized());
  mvc.perform(post("/api/v1/account/chat").with(user(email)).contentType("application/json").content(body)).andExpect(status().isForbidden());
  for(int i=0;i<2;i++)mvc.perform(post("/api/v1/account/chat").with(user(email)).with(csrf()).contentType("application/json").content(body)).andExpect(status().isOk());
  mvc.perform(get("/api/v1/account/chat").with(user(email))).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].body").value("Xin hỗ trợ đặt tour"));
  mvc.perform(get("/api/v1/account/chat").param("email",email).with(user("other@test.vn"))).andExpect(jsonPath("$.length()").value(0));
  mvc.perform(get("/api/v1/admin/chat").with(user(email))).andExpect(status().isForbidden());
  mvc.perform(get("/api/v1/admin/chat").with(user("admin@test.vn").roles("ADMIN"))).andExpect(status().isOk()).andExpect(jsonPath("$[0].email").value(email)).andExpect(jsonPath("$[0].waiting").value(1));
  mvc.perform(post("/api/v1/admin/chat/messages").param("email",email).with(user("admin@test.vn").roles("ADMIN")).with(csrf()).contentType("application/json").content(payload("CSKH đã tiếp nhận"))).andExpect(status().isOk());
  mvc.perform(get("/api/v1/account/chat").with(user(email))).andExpect(jsonPath("$.length()").value(2)).andExpect(jsonPath("$[1].fromAdmin").value(true));
  mvc.perform(get("/api/v1/admin/chat").with(user("admin@test.vn").roles("ADMIN"))).andExpect(jsonPath("$[0].waiting").value(0));
 }
 @Test void rejectsEmptyMessageAndLimitsSpam() throws Exception {
  String email="limit-"+java.util.UUID.randomUUID()+"@test.vn";
  mvc.perform(post("/api/v1/account/chat").with(user(email)).with(csrf()).contentType("application/json").content(payload("   "))).andExpect(status().isBadRequest());
  for(int i=0;i<15;i++)mvc.perform(post("/api/v1/account/chat").with(user(email)).with(csrf()).contentType("application/json").content(payload("Test"))).andExpect(status().isOk());
  mvc.perform(post("/api/v1/account/chat").with(user(email)).with(csrf()).contentType("application/json").content(payload("Too many"))).andExpect(status().isTooManyRequests());
 }
 @Test void onlyAdminCanDeleteWholeConversation() throws Exception {
  String email="delete-"+java.util.UUID.randomUUID()+"@test.vn",other="keep-"+java.util.UUID.randomUUID()+"@test.vn";
  for(String who:java.util.List.of(email,other))mvc.perform(post("/api/v1/account/chat").with(user(who)).with(csrf()).contentType("application/json").content(payload("Hello"))).andExpect(status().isOk());
  mvc.perform(post("/api/v1/admin/chat/messages").param("email",email).with(user("admin@test.vn").roles("ADMIN")).with(csrf()).contentType("application/json").content(payload("Reply"))).andExpect(status().isOk());
  mvc.perform(delete("/api/v1/admin/chat/messages").param("email",email).with(user(email)).with(csrf())).andExpect(status().isForbidden());
  mvc.perform(delete("/api/v1/admin/chat/messages").param("email",email).with(user("admin@test.vn").roles("ADMIN"))).andExpect(status().isForbidden());
  mvc.perform(delete("/api/v1/admin/chat/messages").param("email",email).with(user("admin@test.vn").roles("ADMIN")).with(csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.deleted").value(2));
  mvc.perform(get("/api/v1/admin/chat").with(user("admin@test.vn").roles("ADMIN"))).andExpect(jsonPath("$[?(@.email=='"+email+"')]").isEmpty()).andExpect(jsonPath("$[?(@.email=='"+other+"')]").isNotEmpty());
  mvc.perform(post("/api/v1/admin/chat/messages").param("email",email).with(user("admin@test.vn").roles("ADMIN")).with(csrf()).contentType("application/json").content(payload("Late reply"))).andExpect(status().isNotFound());
  mvc.perform(get("/api/v1/account/chat").with(user(email))).andExpect(jsonPath("$.length()").value(0));
  mvc.perform(get("/api/v1/account/chat/state").param("cursor","1").with(user(email))).andExpect(jsonPath("$.reset").value(true));
  mvc.perform(get("/api/v1/account/chat").with(user(other))).andExpect(jsonPath("$.length()").value(1));
  mvc.perform(post("/api/v1/account/chat").with(user(email)).with(csrf()).contentType("application/json").content(payload("New chat"))).andExpect(status().isOk());
 }
 @Test void customerClearsOnlyTheirOwnViewAndAdminKeepsHistory() throws Exception {
  String email="hide-"+java.util.UUID.randomUUID()+"@test.vn",other="peer-"+java.util.UUID.randomUUID()+"@test.vn";
  var admin=user("admin@test.vn").roles("ADMIN");
  for(String who:java.util.List.of(email,other))mvc.perform(post("/api/v1/account/chat").with(user(who)).with(csrf()).contentType("application/json").content(payload("Câu hỏi cũ"))).andExpect(status().isOk());
  mvc.perform(post("/api/v1/admin/chat/messages").param("email",email).with(admin).with(csrf()).contentType("application/json").content(payload("Trả lời cũ"))).andExpect(status().isOk());
  String oldest=String.valueOf(com.jayway.jsonpath.JsonPath.<Number>read(mvc.perform(get("/api/v1/account/chat").with(user(email))).andReturn().getResponse().getContentAsString(),"$[0].id"));
  mvc.perform(delete("/api/v1/account/chat").with(user(email))).andExpect(status().isForbidden());
  mvc.perform(delete("/api/v1/account/chat").with(user(email)).with(csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.hidden").value(2));
  mvc.perform(get("/api/v1/account/chat").with(user(email))).andExpect(jsonPath("$.length()").value(0));
  mvc.perform(get("/api/v1/account/chat/state").param("cursor",oldest).with(user(email))).andExpect(jsonPath("$.reset").value(true));
  mvc.perform(get("/api/v1/admin/chat/messages").param("email",email).with(admin)).andExpect(jsonPath("$.length()").value(2));
  mvc.perform(get("/api/v1/admin/chat/state").param("email",email).param("cursor",oldest).with(admin)).andExpect(jsonPath("$.reset").value(false));
  mvc.perform(get("/api/v1/admin/chat").with(admin)).andExpect(jsonPath("$[?(@.email=='"+email+"')]").isNotEmpty());
  mvc.perform(get("/api/v1/account/chat").with(user(other))).andExpect(jsonPath("$.length()").value(1));
  mvc.perform(post("/api/v1/admin/chat/messages").param("email",email).with(admin).with(csrf()).contentType("application/json").content(payload("Tin mới"))).andExpect(status().isOk());
  mvc.perform(get("/api/v1/account/chat").with(user(email))).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].body").value("Tin mới"));
  mvc.perform(delete("/api/v1/account/chat").with(user(email)).with(csrf())).andExpect(jsonPath("$.hidden").value(1));
  mvc.perform(delete("/api/v1/account/chat").with(user(email)).with(csrf())).andExpect(jsonPath("$.hidden").value(0));
  mvc.perform(get("/api/v1/admin/chat/messages").param("email",email).with(admin)).andExpect(jsonPath("$.length()").value(3));
 }
}
