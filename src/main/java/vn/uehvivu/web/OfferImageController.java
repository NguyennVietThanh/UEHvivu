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
 private final vn.uehvivu.service.AdminLog log;
 public OfferImageController(JdbcTemplate db,PhotoCredits credits,vn.uehvivu.service.AdminLog log){this.db=db;this.credits=credits;this.log=log;}
 private static Map<String,Object> stockPhoto(Map<String,Object> photo,int position,Object url,Object thumb){
  var entry=new java.util.HashMap<String,Object>(photo);
  entry.put("position",position);entry.put("url",url);entry.put("thumb",thumb);
  entry.put("caption","Ảnh tham khảo điểm đến — "+photo.get("title")+". Không phải ảnh xác nhận xe, phòng hoặc tiện ích đi kèm.");
  return entry;
 }
 @PostMapping("/api/v1/admin/offers/{id}/images")
 @Transactional(rollbackFor=Exception.class)
 public Map<String,Object> uploadBatch(@PathVariable Long id,@RequestParam("files") java.util.List<MultipartFile> files,java.security.Principal p) throws IOException {
  if(files.isEmpty()||files.size()>5)throw new Problem(400,"Chọn từ 1 đến 5 ảnh.");
  for(int i=0;i<files.size();i++)uploadSlot(id,i+1,files.get(i));
  db.update("DELETE FROM offer_gallery WHERE offer_id=? AND position>?",id,files.size());
  String title=db.queryForList("SELECT title FROM offers WHERE id=?",String.class,id).stream().findFirst().orElse("#"+id);
  log.record(p.getName(),"CATALOG","Thay ảnh dịch vụ “"+title+"” ("+files.size()+" ảnh)","/offers/"+id);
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
    normalized=normalize(reader.read(0),format.equalsIgnoreCase("JPEG"));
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
 private static final int MAX_WIDTH=2000;
 /** Re-encodes an upload (drops metadata) at most 2000px wide; photos stay JPEG instead of growing into multi-MB PNGs. */
 static byte[] normalize(java.awt.image.BufferedImage image,boolean jpeg) throws IOException {
  int type=!jpeg&&image.getColorModel().hasAlpha()?java.awt.image.BufferedImage.TYPE_INT_ARGB:java.awt.image.BufferedImage.TYPE_INT_RGB;
  // Halve in steps before the final size: one big bicubic jump from 6000px would alias fine detail.
  do {
   int w=Math.max(Math.min(MAX_WIDTH,image.getWidth()),image.getWidth()/2),h=Math.max(1,(int)Math.round(image.getHeight()*(double)w/image.getWidth()));
   var next=new java.awt.image.BufferedImage(w,h,type);var g=next.createGraphics();
   g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
   g.setRenderingHint(java.awt.RenderingHints.KEY_RENDERING,java.awt.RenderingHints.VALUE_RENDER_QUALITY);
   if(jpeg){g.setColor(java.awt.Color.WHITE);g.fillRect(0,0,w,h);}
   g.drawImage(image,0,0,w,h,null);g.dispose();image=next;
  } while(image.getWidth()>MAX_WIDTH);
  var out=new ByteArrayOutputStream();
  if(!jpeg){ImageIO.write(image,"png",out);return out.toByteArray();}
  var writer=ImageIO.getImageWritersByFormatName("jpeg").next();
  var param=writer.getDefaultWriteParam();param.setCompressionMode(javax.imageio.ImageWriteParam.MODE_EXPLICIT);param.setCompressionQuality(0.86f);
  try(var ios=ImageIO.createImageOutputStream(out)){writer.setOutput(ios);writer.write(null,new javax.imageio.IIOImage(image,null,null),param);}finally{writer.dispose();}
  return out.toByteArray();
 }
 /** Same URL after a re-upload, so browsers revalidate (no-cache) and get a body-less 304 while the ETag still matches. */
 private static ResponseEntity<byte[]> stored(byte[] data){
  boolean jpeg=data.length>2&&(data[0]&0xFF)==0xFF&&(data[1]&0xFF)==0xD8;
  return ResponseEntity.ok().contentType(jpeg?MediaType.IMAGE_JPEG:MediaType.IMAGE_PNG).cacheControl(CacheControl.noCache()).eTag(org.springframework.util.DigestUtils.md5DigestAsHex(data)).header("X-Content-Type-Options","nosniff").body(data);
 }
 @GetMapping("/service-images/{id}")
 public ResponseEntity<byte[]> image(@PathVariable Long id){
  var rows=db.query("SELECT image_data FROM offer_images WHERE offer_id=?",(rs,n)->rs.getBytes(1),id);
  if(rows.isEmpty())throw new Problem(404,"Không tìm thấy ảnh.");
  return stored(rows.getFirst());
 }
 @GetMapping("/api/v1/offers/{id}/images")
 public java.util.List<Map<String,Object>> gallery(@PathVariable Long id){
  var result=new java.util.ArrayList<Map<String,Object>>();
  var imageKey=new String[1];
  var kind=new String[1];
  db.query("SELECT kind,image_key FROM offers WHERE id=?",rs->{kind[0]=rs.getString(1);imageKey[0]=rs.getString(2);result.add(Map.of("position",1,"url",new Display().offerImage(kind[0],imageKey[0]),"thumb",new Display().offerThumb(kind[0],imageKey[0])));},id);
  if(result.isEmpty())throw new Problem(404,"Không tìm thấy dịch vụ.");
  db.query("SELECT position FROM offer_gallery WHERE offer_id=? ORDER BY position",rs->{int p=rs.getInt(1);result.add(Map.of("position",p,"url","/service-images/"+id+"/"+p,"thumb","/service-images/"+id+"/"+p));},id);
  // An uploaded collection is authoritative: never mix it with any default gallery.
  if(result.size()==1 && !result.getFirst().get("url").toString().startsWith("/service-images/")) {
   if("BUS".equals(kind[0])||"ROOM".equals(kind[0])) {
    String slug="BUS".equals(kind[0])?"bus":"room";
    String label="BUS".equals(kind[0])?"xe":"phòng";
    for(int position=2;position<=5;position++)result.add(Map.of(
      "position",position,
      "url","/images/service-"+slug+"-"+position+".jpg",
      "thumb","/images/thumbs/service-"+slug+"-"+position+".jpg",
      "caption","Ảnh minh họa cùng bộ "+label+" của dịch vụ."
    ));
   } else {
    String destination=db.queryForObject("SELECT destination FROM offers WHERE id=?",String.class,id);
    // Keep five destination-related frames. The cover is a crop of one licensed photo; the original
    // is also useful in the gallery because it shows the full composition instead of the card crop.
    Object coverUrl=result.getFirst().get("url");
    String source=coverUrl.equals("/images/"+imageKey[0]+".jpg")?PhotoCredits.COVER_SOURCES.get(imageKey[0]):null;
    if(source!=null)credits.byUrl(source).ifPresent(photo->result.set(0,stockPhoto(photo,1,coverUrl,result.getFirst().get("thumb"))));
    credits.all().stream().filter(photo->destination.equals(photo.get("destination"))).limit(4).forEach(photo->result.add(stockPhoto(photo,((Number)photo.get("position")).intValue(),photo.get("url"),photo.get("url").toString().replace("/images/destinations/","/images/destinations/thumbs/"))));
   }
  }
  return result;
 }
 @GetMapping("/service-images/{id}/{position}")
 public ResponseEntity<byte[]> galleryImage(@PathVariable Long id,@PathVariable int position){
  if(position==1)return image(id);
  var rows=db.query("SELECT image_data FROM offer_gallery WHERE offer_id=? AND position=?",(rs,n)->rs.getBytes(1),id,position);
  if(rows.isEmpty())throw new Problem(404,"Không tìm thấy ảnh.");
  return stored(rows.getFirst());
 }
}
