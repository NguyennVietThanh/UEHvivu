package vn.uehvivu;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.*;
@org.springframework.test.context.TestExecutionListeners(listeners = org.springframework.test.context.support.DependencyInjectionTestExecutionListener.class, mergeMode = org.springframework.test.context.TestExecutionListeners.MergeMode.REPLACE_DEFAULTS)
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class SupportIntegrationTest {
 @Autowired MockMvc mvc;
 @Autowired JdbcTemplate db;
 @Test void vehicleAndRoomGalleriesUseFiveRelatedServicePhotos() throws Exception {
  Long busId=db.queryForObject("SELECT MIN(id) FROM offers WHERE kind='BUS' AND image_key NOT LIKE 'upload%'",Long.class);
  Long roomId=db.queryForObject("SELECT MIN(id) FROM offers WHERE kind='ROOM' AND image_key NOT LIKE 'upload%'",Long.class);
  mvc.perform(get("/api/v1/offers/"+busId+"/images"))
    .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(5))
    .andExpect(jsonPath("$[0].url").value("/images/service-bus.jpg"))
    .andExpect(jsonPath("$[1].url").value("/images/service-bus-2.jpg"))
    .andExpect(jsonPath("$[4].url").value("/images/service-bus-5.jpg"))
    .andExpect(jsonPath("$[?(@.url =~ /.*destinations.*/)]").isEmpty());
  mvc.perform(get("/api/v1/offers/"+roomId+"/images"))
    .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(5))
    .andExpect(jsonPath("$[0].url").value("/images/service-room.jpg"))
    .andExpect(jsonPath("$[1].url").value("/images/service-room-2.jpg"))
    .andExpect(jsonPath("$[4].url").value("/images/service-room-5.jpg"))
    .andExpect(jsonPath("$[?(@.url =~ /.*destinations.*/)]").isEmpty());
 }
 @Test void destinationGalleryAndUploadedCollectionStaySeparate() throws Exception {
  Long id=db.queryForObject("SELECT MAX(id) FROM offers WHERE destination='hagiang' AND kind='TOUR'",Long.class);
  // The stock cover is a card crop; the gallery also includes all four full destination photos.
  mvc.perform(get("/api/v1/offers/"+id+"/images")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(5)).andExpect(jsonPath("$[0].url").value("/images/hagiang.jpg")).andExpect(jsonPath("$[0].source").exists()).andExpect(jsonPath("$[?(@.url=='/images/destinations/hagiang-4.jpg')]").isNotEmpty()).andExpect(jsonPath("$[0].thumb").value("/images/thumbs/hagiang.jpg")).andExpect(jsonPath("$[1].url").value("/images/destinations/hagiang-2.jpg")).andExpect(jsonPath("$[1].thumb").value("/images/destinations/thumbs/hagiang-2.jpg")).andExpect(jsonPath("$[1].source").exists());
  var bytes=new java.io.ByteArrayOutputStream();
  javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(20,20,java.awt.image.BufferedImage.TYPE_INT_RGB),"png",bytes);
  var file=new org.springframework.mock.web.MockMultipartFile("files","photo.png","image/png",bytes.toByteArray());
  String url="/api/v1/admin/offers/"+id+"/images";
  mvc.perform(multipart(url).file(file).with(user("admin@example.com").roles("ADMIN")).with(csrf())).andExpect(status().isOk());
  mvc.perform(get("/api/v1/offers/"+id+"/images")).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].url").value("/service-images/"+id));
  mvc.perform(multipart(url).file(file).file(new org.springframework.mock.web.MockMultipartFile("files","broken.jpg","image/jpeg",new byte[]{1,2})).with(user("admin@example.com").roles("ADMIN")).with(csrf())).andExpect(status().isBadRequest());
  mvc.perform(get("/api/v1/offers/"+id+"/images")).andExpect(jsonPath("$.length()").value(1));
  mvc.perform(multipart(url).file(file).file(file).file(file).file(file).file(file).file(file).with(user("admin@example.com").roles("ADMIN")).with(csrf())).andExpect(status().isBadRequest());
 }
 @Test void imageUploadValidatesContentAndAdminRights() throws Exception {
  Long id=db.queryForObject("SELECT MIN(id) FROM offers",Long.class);
  var bytes=new java.io.ByteArrayOutputStream();
  javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(20,20,java.awt.image.BufferedImage.TYPE_INT_RGB),"png",bytes);
  var file=new org.springframework.mock.web.MockMultipartFile("file","photo.png","image/png",bytes.toByteArray());
  String url="/api/v1/admin/offers/"+id+"/image";
  mvc.perform(multipart(url).file(file).with(user("customer@example.com")).with(csrf())).andExpect(status().isForbidden());
  mvc.perform(multipart(url).file(new org.springframework.mock.web.MockMultipartFile("file","bad.png","image/png","not an image".getBytes())).with(user("admin@example.com").roles("ADMIN")).with(csrf())).andExpect(status().isBadRequest());
  mvc.perform(multipart(url).file(file).with(user("admin@example.com").roles("ADMIN")).with(csrf())).andExpect(status().isOk());
  String etag=mvc.perform(get("/service-images/"+id)).andExpect(status().isOk()).andExpect(content().contentType("image/png")).andExpect(header().string("Cache-Control","no-cache")).andReturn().getResponse().getHeader("ETag");
  mvc.perform(get("/service-images/"+id).header("If-None-Match",etag)).andExpect(status().isNotModified());
  var jpeg=new java.io.ByteArrayOutputStream();
  javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(2600,1300,java.awt.image.BufferedImage.TYPE_INT_RGB),"jpg",jpeg);
  mvc.perform(multipart(url).file(new org.springframework.mock.web.MockMultipartFile("file","photo.jpg","image/jpeg",jpeg.toByteArray())).with(user("admin@example.com").roles("ADMIN")).with(csrf())).andExpect(status().isOk());
  byte[] stored=mvc.perform(get("/service-images/"+id).header("If-None-Match",etag)).andExpect(status().isOk()).andExpect(content().contentType("image/jpeg")).andReturn().getResponse().getContentAsByteArray();
  org.junit.jupiter.api.Assertions.assertEquals(2000,javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(stored)).getWidth());
  mvc.perform(multipart(url).file(file).with(user("admin@example.com").roles("ADMIN")).with(csrf())).andExpect(status().isOk());
  for(int position=2;position<=5;position++)mvc.perform(multipart("/api/v1/admin/offers/"+id+"/images/"+position).file(file).with(user("admin@example.com").roles("ADMIN")).with(csrf())).andExpect(status().isOk());
  mvc.perform(get("/api/v1/offers/"+id+"/images")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(5));
  mvc.perform(get("/service-images/"+id+"/5")).andExpect(status().isOk()).andExpect(content().contentType("image/png"));
  mvc.perform(multipart("/api/v1/admin/offers/"+id+"/images/6").file(file).with(user("admin@example.com").roles("ADMIN")).with(csrf())).andExpect(status().isBadRequest());
  org.junit.jupiter.api.Assertions.assertEquals("/service-images/"+id,new vn.uehvivu.web.Display().offerImage("ROOM","upload"+id));
 }
 @Test void supportIsPrivateAndAdminCanReply() throws Exception {
  String email="support-"+java.util.UUID.randomUUID()+"@example.com";
  mvc.perform(post("/account/support").with(user(email)).with(csrf()).param("subject","Hỗ trợ lịch đi").param("message","Xin kiểm tra mã đơn của tôi")).andExpect(status().is3xxRedirection());
  Long id=db.queryForObject("SELECT MAX(id) FROM support_requests WHERE account_email=?",Long.class,email);
  mvc.perform(get("/account/support").with(user(email))).andExpect(status().isOk()).andExpect(content().string(containsString("Xin kiểm tra mã đơn")));
  mvc.perform(get("/account/support").with(user("other@example.com"))).andExpect(content().string(not(containsString("Xin kiểm tra mã đơn"))));
  mvc.perform(post("/admin/support/"+id+"/reply").with(user(email)).with(csrf()).param("reply","Không được phép")).andExpect(status().isForbidden());
  mvc.perform(post("/admin/support/"+id+"/reply").with(user("admin@example.com").roles("ADMIN")).with(csrf()).param("reply","Đã tiếp nhận lịch đi")).andExpect(status().is3xxRedirection());
  mvc.perform(get("/account/support").with(user(email))).andExpect(content().string(containsString("Đã tiếp nhận lịch đi")));
  mvc.perform(post("/admin/support/999999999/reply").with(user("admin@example.com").roles("ADMIN")).with(csrf()).param("reply","Không có yêu cầu")).andExpect(status().isNotFound()).andExpect(content().string(containsString("Không tìm thấy yêu cầu")));
 }
 @Test void rejectsMissingCsrf() throws Exception {
  mvc.perform(post("/account/support").with(user("someone@example.com")).param("subject","Test").param("message","Test")).andExpect(status().isForbidden());
 }
 @Test void storefrontHasHeadlinePreviewTagsWorkingSearchAndPhotoCredits() throws Exception {
  mvc.perform(get("/")).andExpect(status().isOk())
   .andExpect(content().string(containsString("<h1>Tour &amp; combo du lịch khắp Việt Nam</h1>")))
   .andExpect(content().string(containsString("Giữ chỗ 15 phút · Hỗ trợ qua Zalo")))
   .andExpect(content().string(containsString("property=\"og:image\" content=\"http://localhost/images/destinations/halong-4.jpg\"")))
   .andExpect(content().string(containsString("/images/thumbs/")))
   .andExpect(content().string(not(containsString("danang-hoian"))));
  mvc.perform(get("/explore").param("kind","TOUR").param("destination","danang")).andExpect(status().isOk());
  mvc.perform(get("/image-credits")).andExpect(status().isOk()).andExpect(content().string(containsString("Trantuonglam"))).andExpect(content().string(not(containsString("[//commons"))));
 }
}
