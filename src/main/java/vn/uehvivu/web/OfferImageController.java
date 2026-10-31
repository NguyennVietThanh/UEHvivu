package vn.uehvivu.web;

import java.io.*;
import java.util.Map;
import javax.imageio.ImageIO;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import vn.uehvivu.service.Problem;

@RestController
public class OfferImageController {
 private final JdbcTemplate db;
 private final PhotoCredits credits;
 public OfferImageController(JdbcTemplate db,PhotoCredits credits){this.db=db;this.credits=credits;}
 private static Map<String,Object> stockPhoto(Map<String,Object> photo,int position,Object url){
  var entry=new java.util.HashMap<String,Object>(photo);
  entry.put("position",position);entry.put("url",url);
  entry.put("caption","Ảnh tham khảo điểm đến — "+photo.get("title")+". Không phải ảnh xác nhận xe, phòng hoặc tiện ích đi kèm.");
  return entry;
 }
 @PostMapping("/api/v1/admin/offers/{id}/images")
 @Transactional(rollbackFor=Exception.class)
 public Map<String,Object> uploadBatch(@PathVariable Long id,@RequestParam("files") java.util.List<MultipartFile> files) throws IOException {
  if(files.isEmpty()||files.size()>5)throw new Problem(400,"Chọn từ 1 đến 5 ảnh.");
  for(int i=0;i<files.size();i++)uploadSlot(id,i+1,files.get(i));
  db.update("DELETE FROM offer_gallery WHERE offer_id=? AND position>?",id,files.size());
  return Map.of("count",files.size());
 }
 @PostMapping("/api/v1/admin/offers/{id}/image")
 @Transactional
 public Map<String,String> upload(@PathVariable Long id,@RequestParam("file") MultipartFile file) throws IOException {
  return uploadSlot(id,1,file);
 }
 @PostMapping("/api/v1/admin/offers/{id}/images/{position}")
 @Transactional
 public Map<String,String> uploadSlot(@PathVariable Long id,@PathVariable int position,@RequestParam("file") MultipartFile file) throws IOException {
  if(position<1||position>5)throw new Problem(400,"Chọn vị trí ảnh từ 1 đến 5.");
  if(file.isEmpty()||file.getSize()>5*1024*1024)throw new Problem(400,"Chọn ảnh JPG hoặc PNG, tối đa 5 MB.");
  byte[] normalized;
  try(var input=ImageIO.createImageInputStream(file.getInputStream())) {
   var readers=ImageIO.getImageReaders(input);
   if(!readers.hasNext())throw new Problem(400,"Tệp không phải ảnh JPG hoặc PNG hợp lệ.");
   var reader=readers.next();
   try {
    String format=reader.getFormatName();
    if(!format.equalsIgnoreCase("JPEG")&&!format.equalsIgnoreCase("PNG"))throw new Problem(400,"Chỉ hỗ trợ JPG và PNG.");
    reader.setInput(input);
    int w=reader.getWidth(0),h=reader.getHeight(0);
    if(w<1||h<1||w>6000||h>6000||(long)w*h>16000000)throw new Problem(400,"Ảnh tối đa 6.000 pixel mỗi chiều và 16 triệu pixel.");
    var image=reader.read(0);var out=new ByteArrayOutputStream();ImageIO.write(image,"png",out);normalized=out.toByteArray();
    if(normalized.length>20*1024*1024)throw new Problem(400,"Ảnh quá lớn sau xử lý. Vui lòng chọn ảnh nhỏ hơn.");
   } finally {reader.dispose();}
  } catch(javax.imageio.IIOException e){throw new Problem(400,"Ảnh bị hỏng hoặc không đọc được.");}
  if(db.queryForObject("SELECT COUNT(*) FROM offers WHERE id=?",Integer.class,id)==0)throw new Problem(404,"Không tìm thấy dịch vụ.");
  if(position>1){
   if(db.update("UPDATE offer_gallery SET image_data=? WHERE offer_id=? AND position=?",normalized,id,position)==0)db.update("INSERT INTO offer_gallery(offer_id,position,image_data) VALUES(?,?,?)",id,position,normalized);
   return Map.of("url","/service-images/"+id+"/"+position);
  }
  db.update("UPDATE offers SET image_key=? WHERE id=?","upload"+id,id);
  if(db.update("UPDATE offer_images SET image_data=? WHERE offer_id=?",normalized,id)==0)db.update("INSERT INTO offer_images(offer_id,image_data) VALUES(?,?)",id,normalized);
  return Map.of("url","/service-images/"+id);
 }
 @GetMapping("/service-images/{id}")
 public ResponseEntity<byte[]> image(@PathVariable Long id){
  var rows=db.query("SELECT image_data FROM offer_images WHERE offer_id=?",(rs,n)->rs.getBytes(1),id);
  if(rows.isEmpty())throw new Problem(404,"Không tìm thấy ảnh.");
  return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).cacheControl(CacheControl.noCache()).header("X-Content-Type-Options","nosniff").body(rows.getFirst());
 }
 @GetMapping("/api/v1/offers/{id}/images")
 public java.util.List<Map<String,Object>> gallery(@PathVariable Long id){
  var result=new java.util.ArrayList<Map<String,Object>>();
  var imageKey=new String[1];
  db.query("SELECT kind,image_key FROM offers WHERE id=?",rs->{imageKey[0]=rs.getString(2);result.add(Map.of("position",1,"url",new Display().offerImage(rs.getString(1),imageKey[0])));},id);
  if(result.isEmpty())throw new Problem(404,"Không tìm thấy dịch vụ.");
  db.query("SELECT position FROM offer_gallery WHERE offer_id=? ORDER BY position",rs->{int p=rs.getInt(1);result.add(Map.of("position",p,"url","/service-images/"+id+"/"+p));},id);
  // An uploaded collection is authoritative: never mix it with stock destination photos.
  if(result.size()==1 && !result.getFirst().get("url").toString().startsWith("/service-images/")) {
   String destination=db.queryForObject("SELECT destination FROM offers WHERE id=?",String.class,id);
   // The stock cover is a resized copy of one licensed photo: credit it, and do not show that photo twice.
   Object coverUrl=result.getFirst().get("url");
   String source=coverUrl.equals("/images/"+imageKey[0]+".jpg")?PhotoCredits.COVER_SOURCES.get(imageKey[0]):null;
   if(source!=null)credits.byUrl(source).ifPresent(photo->result.set(0,stockPhoto(photo,1,coverUrl)));
   credits.all().stream().filter(photo->destination.equals(photo.get("destination"))&&!photo.get("url").equals(source)).limit(4).forEach(photo->result.add(stockPhoto(photo,((Number)photo.get("position")).intValue(),photo.get("url"))));
  }
  return result;
 }
 @GetMapping("/service-images/{id}/{position}")
 public ResponseEntity<byte[]> galleryImage(@PathVariable Long id,@PathVariable int position){
  if(position==1)return image(id);
  var rows=db.query("SELECT image_data FROM offer_gallery WHERE offer_id=? AND position=?",(rs,n)->rs.getBytes(1),id,position);
  if(rows.isEmpty())throw new Problem(404,"Không tìm thấy ảnh.");
  return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).cacheControl(CacheControl.noCache()).header("X-Content-Type-Options","nosniff").body(rows.getFirst());
 }
}
