package db.migration;

import java.math.BigDecimal;
import java.sql.*;
import java.time.*;
import java.util.*;

/**
 * Domestic catalog added by migration V8: thirteen destinations in five regions, a package tour
 * for each new destination, two bus + hotel combos, day-by-day programmes and 150 days of
 * departures. It also enriches the three original destinations (Đà Lạt, Phú Quốc, Vũng Tàu)
 * where they already exist, without changing prices, stock or bookings.
 *
 * <p>Plain JDBC so the same code runs on SQL Server and on H2. Partners, prices and departures are
 * sample data of the course project.
 */
public final class DomesticTours {
  private DomesticTours() {}

  public record Dest(String code, String name, String region, String tagline, int sortOrder) {}

  public record Day(String title, String meals, String body) {}

  /** weekdays: 1 = Monday … 7 = Sunday; empty means every day. */
  record Tour(
      String dest,
      String title,
      String description,
      int price,
      int nights,
      int discount,
      String departure,
      String transport,
      String badge,
      String highlights,
      String includes,
      String excludes,
      int[] weekdays,
      int seats,
      List<Day> days) {}

  /** Round-trip bus plus a double room for every night of the package. */
  record Combo(
      String dest,
      String title,
      String subtitle,
      String description,
      int busPrice,
      int nights,
      int discount,
      String transport,
      String badge,
      String highlights,
      String includes,
      String excludes,
      String outbound,
      String inbound,
      String room,
      int nightly,
      List<Day> days) {}

  /** Details for an offer created before V8; a null title matches every offer of that kind. */
  public record Enrichment(
      String dest,
      String kind,
      String title,
      String departure,
      String transport,
      String badge,
      String highlights,
      String includes,
      String excludes,
      List<Day> days) {}

  public static final List<Dest> DESTINATIONS =
      List.of(
          new Dest("hagiang", "Hà Giang", "mien-bac", "Cao nguyên đá và những cung đèo hùng vĩ", 10),
          new Dest("sapa", "Sa Pa", "mien-bac", "Ruộng bậc thang và nóc nhà Đông Dương", 20),
          new Dest("halong", "Hạ Long", "mien-bac", "Kỳ quan vịnh biển giữa muôn đảo đá", 30),
          new Dest("ninhbinh", "Ninh Bình", "mien-bac", "Non nước Tràng An, chùa cổ và hang động", 40),
          new Dest("hue", "Huế", "mien-trung", "Cố đô trầm mặc bên dòng sông Hương", 50),
          new Dest("danang", "Đà Nẵng – Hội An", "mien-trung", "Phố biển năng động và phố cổ đèn lồng", 60),
          new Dest("quynhon", "Quy Nhơn", "mien-trung", "Biển xanh hoang sơ, ghềnh đá kỳ thú", 70),
          new Dest("nhatrang", "Nha Trang", "mien-trung", "Vịnh biển, đảo xanh và nắng vàng", 80),
          new Dest("dalat", "Đà Lạt", "tay-nguyen", "Cao nguyên mộng mơ, rừng thông và sương sớm", 90),
          new Dest("vungtau", "Vũng Tàu", "dong-nam-bo", "Biển gần thành phố cho những ngày cuối tuần", 100),
          new Dest("condao", "Côn Đảo", "dong-nam-bo", "Đảo thiêng, biển trong và rừng nguyên sinh", 110),
          new Dest("cantho", "Cần Thơ", "tay-nam-bo", "Chợ nổi, miệt vườn và sông nước miền Tây", 120),
          new Dest("phuquoc", "Phú Quốc", "tay-nam-bo", "Đảo ngọc, hoàng hôn và biển xanh", 130));

  private static final String BUS_INCLUDES =
      """
      Xe du lịch đời mới đưa đón theo chương trình
      Khách sạn 3 sao, phòng 2 khách
      Các bữa ăn theo chương trình
      Vé tham quan các điểm trong chương trình
      Hướng dẫn viên suốt tuyến
      Bảo hiểm du lịch""";

  private static final String FLIGHT_INCLUDES =
      """
      Vé máy bay khứ hồi hạng phổ thông, 20 kg hành lý ký gửi
      Xe du lịch đưa đón theo chương trình
      Khách sạn 3–4 sao, phòng 2 khách
      Các bữa ăn theo chương trình
      Vé tham quan các điểm trong chương trình
      Hướng dẫn viên địa phương
      Bảo hiểm du lịch""";

  private static final String EXCLUDES =
      """
      Chi phí cá nhân, giặt ủi, điện thoại
      Đồ uống trong các bữa ăn
      Phụ thu phòng đơn
      Tiền bồi dưỡng hướng dẫn viên và tài xế""";

  static final List<Tour> TOURS =
      List.of(
          new Tour(
              "hagiang",
              "Hà Giang: Đồng Văn – Mã Pí Lèng – Sông Nho Quế – Cột cờ Lũng Cú",
              "Hành trình chinh phục cao nguyên đá Đồng Văn: vượt những cung đèo nổi tiếng, đứng trên"
                  + " điểm cực Bắc của Tổ quốc và đi thuyền giữa hẻm vực sông Nho Quế.",
              4290000,
              3,
              0,
              "Hà Nội",
              "Xe du lịch",
              "Bán chạy",
              """
              Đèo Mã Pí Lèng và hẻm Tu Sản nhìn từ sông Nho Quế
              Cột cờ Lũng Cú – điểm cực Bắc Việt Nam
              Phố cổ Đồng Văn và dinh thự họ Vương
              Cổng trời Quản Bạ, núi Đôi Cô Tiên""",
              BUS_INCLUDES + "\nVé thuyền trên sông Nho Quế",
              EXCLUDES,
              new int[] {4, 6},
              20,
              List.of(
                  new Day(
                      "Hà Nội – Hà Giang – Cổng trời Quản Bạ",
                      "Trưa, tối",
                      "Xe đón quý khách tại Hà Nội, khởi hành đi Hà Giang. Dừng chụp ảnh cột mốc"
                          + " Km0, chinh phục Cổng trời Quản Bạ và ngắm núi Đôi Cô Tiên. Nhận phòng,"
                          + " ăn tối với món đặc sản vùng cao."),
                  new Day(
                      "Quản Bạ – Yên Minh – Lũng Cú – Đồng Văn",
                      "Sáng, trưa, tối",
                      "Băng qua rừng thông Yên Minh, ghé dinh thự họ Vương, lên Cột cờ Lũng Cú."
                          + " Chiều tối dạo phố cổ Đồng Văn."),
                  new Day(
                      "Đồng Văn – Mã Pí Lèng – Sông Nho Quế – Mèo Vạc",
                      "Sáng, trưa, tối",
                      "Chinh phục đèo Mã Pí Lèng, đi thuyền trên sông Nho Quế ngắm hẻm Tu Sản."
                          + " Chiều ghé chợ phiên (tùy ngày) và nghỉ đêm tại Mèo Vạc."),
                  new Day(
                      "Hà Giang – Hà Nội",
                      "Sáng, trưa",
                      "Ăn sáng, khởi hành về Hà Nội, dừng chân mua đặc sản. Về đến Hà Nội buổi"
                          + " tối, kết thúc chương trình."))),
          new Tour(
              "sapa",
              "Sa Pa: Đỉnh Fansipan – Bản Cát Cát – Thung lũng Mường Hoa",
              "Ba ngày giữa núi rừng Tây Bắc: cáp treo lên nóc nhà Đông Dương, đi bộ qua bản làng"
                  + " và ngắm ruộng bậc thang thung lũng Mường Hoa.",
              3590000,
              2,
              10,
              "Hà Nội",
              "Xe du lịch",
              "Giá tốt",
              """
              Cáp treo lên đỉnh Fansipan 3.143 m
              Bản Cát Cát và thác Tiên Sa
              Ruộng bậc thang thung lũng Mường Hoa, bản Tả Van
              Nhà thờ đá và chợ Sa Pa""",
              BUS_INCLUDES + "\nVé cáp treo Fansipan khứ hồi",
              EXCLUDES,
              new int[] {5, 6},
              25,
              List.of(
                  new Day(
                      "Hà Nội – Sa Pa – Bản Cát Cát",
                      "Trưa, tối",
                      "Khởi hành sáng sớm theo cao tốc Nội Bài – Lào Cai. Chiều tham quan bản Cát"
                          + " Cát của người H'Mông và thác Tiên Sa. Tối tự do dạo nhà thờ đá."),
                  new Day(
                      "Chinh phục Fansipan – Thung lũng Mường Hoa",
                      "Sáng, trưa, tối",
                      "Đi cáp treo lên đỉnh Fansipan. Chiều ngắm ruộng bậc thang thung lũng Mường"
                          + " Hoa và ghé bản Tả Van."),
                  new Day(
                      "Sa Pa – Hà Nội",
                      "Sáng, trưa",
                      "Tham quan chợ Sa Pa, mua đặc sản. Khởi hành về Hà Nội, đến nơi khoảng"
                          + " 19:00."))),
          new Tour(
              "halong",
              "Hạ Long: Du thuyền ngủ đêm trên vịnh – Hang Sửng Sốt – Đảo Ti Tốp",
              "Một đêm trên du thuyền giữa vịnh Hạ Long: chèo kayak, khám phá hang động và đón bình"
                  + " minh trên boong tàu.",
              2890000,
              1,
              0,
              "Hà Nội",
              "Xe du lịch + du thuyền",
              "",
              """
              Ngủ đêm trên du thuyền giữa vịnh
              Hang Sửng Sốt và chèo kayak
              Toàn cảnh vịnh từ đỉnh đảo Ti Tốp
              Hòn Gà Chọi, hòn Đỉnh Hương""",
              """
              Xe du lịch Hà Nội – Hạ Long khứ hồi
              Cabin đôi trên du thuyền 1 đêm
              Các bữa ăn trên du thuyền
              Vé tham quan vịnh, kayak
              Hướng dẫn viên suốt tuyến
              Bảo hiểm du lịch""",
              EXCLUDES,
              new int[] {3, 5, 6, 7},
              24,
              List.of(
                  new Day(
                      "Hà Nội – Hạ Long – Du thuyền trên vịnh",
                      "Trưa, tối",
                      "Xe đón tại Hà Nội theo cao tốc đến Hạ Long. Lên du thuyền, ăn trưa khi tàu"
                          + " đi qua hòn Gà Chọi, hòn Đỉnh Hương. Chiều tham quan hang Sửng Sốt, chèo"
                          + " kayak. Nghỉ đêm trên du thuyền."),
                  new Day(
                      "Đảo Ti Tốp – Hà Nội",
                      "Sáng, trưa",
                      "Tập thái cực quyền trên boong, leo đỉnh Ti Tốp ngắm toàn cảnh vịnh. Trả"
                          + " cabin, ăn trưa và về Hà Nội vào chiều tối."))),
          new Tour(
              "ninhbinh",
              "Ninh Bình: Chùa Bái Đính – Tràng An – Hang Múa (trong ngày)",
              "Một ngày trọn vẹn ở vùng non nước Ninh Bình: chùa Bái Đính, thuyền Tràng An xuyên"
                  + " hang và đỉnh Hang Múa nhìn xuống Tam Cốc.",
              1190000,
              0,
              5,
              "Hà Nội",
              "Xe du lịch",
              "Giá tốt",
              """
              Thuyền Tràng An qua các hang xuyên thủy
              Chùa Bái Đính
              Đỉnh Hang Múa nhìn toàn cảnh Tam Cốc
              Cơm cháy, thịt dê núi""",
              """
              Xe du lịch đưa đón Hà Nội – Ninh Bình
              Bữa trưa đặc sản
              Vé thuyền Tràng An, vé Hang Múa
              Hướng dẫn viên suốt tuyến
              Bảo hiểm du lịch""",
              EXCLUDES,
              new int[0],
              30,
              List.of(
                  new Day(
                      "Hà Nội – Bái Đính – Tràng An – Hang Múa",
                      "Trưa",
                      "Khởi hành 7:00, tham quan chùa Bái Đính. Trưa thưởng thức cơm cháy, thịt"
                          + " dê. Chiều đi thuyền Tràng An, leo đỉnh Hang Múa. Về Hà Nội khoảng"
                          + " 19:30."))),
          new Tour(
              "hue",
              "Huế: Đại Nội – Lăng Khải Định – Chùa Thiên Mụ – Ca Huế trên sông Hương",
              "Về cố đô nghe ca Huế trên sông Hương, đi giữa Hoàng thành và các lăng tẩm triều"
                  + " Nguyễn, thưởng thức ẩm thực cung đình.",
              5490000,
              2,
              0,
              "TP. Hồ Chí Minh",
              "Máy bay",
              "",
              """
              Hoàng thành Huế: Ngọ Môn, điện Thái Hòa
              Lăng Khải Định và lăng Tự Đức
              Chùa Thiên Mụ bên sông Hương
              Thuyền rồng nghe ca Huế""",
              FLIGHT_INCLUDES,
              EXCLUDES,
              new int[] {4, 6},
              20,
              List.of(
                  new Day(
                      "TP.HCM – Huế – Chùa Thiên Mụ – Ca Huế",
                      "Trưa, tối",
                      "Đáp chuyến bay đến Huế, xe đón về trung tâm. Chiều tham quan chùa Thiên Mụ,"
                          + " tối đi thuyền rồng nghe ca Huế trên sông Hương."),
                  new Day(
                      "Đại Nội – Lăng Khải Định – Lăng Tự Đức",
                      "Sáng, trưa, tối",
                      "Tham quan Hoàng thành, Ngọ Môn, điện Thái Hòa. Chiều tham quan lăng Khải"
                          + " Định và lăng Tự Đức."),
                  new Day(
                      "Chợ Đông Ba – TP.HCM",
                      "Sáng",
                      "Mua đặc sản tại chợ Đông Ba, xe đưa ra sân bay về TP.HCM."))),
          new Tour(
              "danang",
              "Đà Nẵng – Bà Nà – Phố cổ Hội An – Rừng dừa Bảy Mẫu",
              "Biển Mỹ Khê, Cầu Vàng trên Bà Nà, thuyền thúng rừng dừa và đêm phố cổ Hội An lung"
                  + " linh đèn lồng.",
              6290000,
              3,
              8,
              "TP. Hồ Chí Minh",
              "Máy bay",
              "Giá tốt",
              """
              Cầu Vàng và làng Pháp trên Bà Nà
              Phố cổ Hội An, thả đèn hoa đăng sông Hoài
              Thuyền thúng rừng dừa Bảy Mẫu
              Bán đảo Sơn Trà, biển Mỹ Khê""",
              FLIGHT_INCLUDES + "\nVé cáp treo Bà Nà",
              EXCLUDES + "\nBữa trưa trên Bà Nà",
              new int[] {3, 5, 6},
              25,
              List.of(
                  new Day(
                      "TP.HCM – Đà Nẵng – Bán đảo Sơn Trà",
                      "Trưa, tối",
                      "Đến sân bay Đà Nẵng, tham quan chùa Linh Ứng Sơn Trà, tắm biển Mỹ Khê. Tối"
                          + " ngắm cầu Rồng."),
                  new Day(
                      "Bà Nà – Cầu Vàng",
                      "Sáng, tối",
                      "Đi cáp treo lên Bà Nà, tham quan Cầu Vàng, làng Pháp và vườn hoa. Bữa trưa tự"
                          + " túc trên Bà Nà."),
                  new Day(
                      "Rừng dừa Bảy Mẫu – Phố cổ Hội An",
                      "Sáng, trưa, tối",
                      "Đi thuyền thúng rừng dừa Bảy Mẫu. Chiều dạo phố cổ Hội An: chùa Cầu, nhà cổ,"
                          + " thả đèn hoa đăng trên sông Hoài."),
                  new Day(
                      "Ngũ Hành Sơn – TP.HCM",
                      "Sáng",
                      "Tham quan Ngũ Hành Sơn, làng đá Non Nước, ra sân bay về TP.HCM."))),
          new Tour(
              "quynhon",
              "Quy Nhơn: Kỳ Co – Eo Gió – Ghềnh Ráng Tiên Sa – Tháp Đôi",
              "Biển Kỳ Co trong vắt, con đường ven biển Eo Gió và những ghềnh đá của Quy Nhơn còn"
                  + " nhiều nét hoang sơ.",
              4990000,
              2,
              0,
              "TP. Hồ Chí Minh",
              "Máy bay",
              "Mới",
              """
              Cano ra bãi Kỳ Co, lặn ngắm san hô
              Đường đi bộ ven biển Eo Gió
              Ghềnh Ráng Tiên Sa, tháp Đôi Chăm Pa
              Hải sản làng chài Nhơn Lý""",
              FLIGHT_INCLUDES + "\nCano Kỳ Co, dụng cụ lặn ngắm san hô",
              EXCLUDES,
              new int[] {5},
              20,
              List.of(
                  new Day(
                      "TP.HCM – Quy Nhơn – Ghềnh Ráng – Tháp Đôi",
                      "Trưa, tối",
                      "Bay đến Quy Nhơn. Chiều tham quan Ghềnh Ráng Tiên Sa, mộ Hàn Mặc Tử và tháp"
                          + " Đôi."),
                  new Day(
                      "Kỳ Co – Eo Gió – Nhơn Lý",
                      "Sáng, trưa, tối",
                      "Đi cano ra bãi Kỳ Co, tắm biển, lặn ngắm san hô. Chiều đi bộ trên con đường"
                          + " ven biển Eo Gió, ngắm hoàng hôn."),
                  new Day(
                      "Quy Nhơn – TP.HCM",
                      "Sáng",
                      "Mua đặc sản bánh ít lá gai, chả cá và ra sân bay về TP.HCM."))),
          new Tour(
              "nhatrang",
              "Nha Trang: Tour 4 đảo – Tháp Bà Ponagar – Tắm bùn khoáng",
              "Cano ra các đảo trên vịnh Nha Trang, lặn ngắm san hô, tắm bùn khoáng nóng và thăm"
                  + " Tháp Bà Ponagar.",
              3290000,
              2,
              12,
              "TP. Hồ Chí Minh",
              "Xe giường nằm",
              "Giá tốt",
              """
              Cano 4 đảo, lặn ngắm san hô Hòn Mun
              Tắm bùn khoáng nóng
              Tháp Bà Ponagar
              Hải sản chợ Đầm""",
              BUS_INCLUDES + "\nCano tour đảo, vé tắm bùn",
              EXCLUDES,
              new int[] {4, 5, 6},
              25,
              List.of(
                  new Day(
                      "TP.HCM – Nha Trang",
                      "Trưa, tối",
                      "Xe giường nằm khởi hành sáng sớm, đến Nha Trang buổi chiều. Nhận phòng, tự"
                          + " do tắm biển Trần Phú."),
                  new Day(
                      "Tour 4 đảo vịnh Nha Trang",
                      "Sáng, trưa, tối",
                      "Lên cano tham quan Hòn Mun, lặn ngắm san hô, nghỉ ở bãi Tranh và làng chài"
                          + " trên vịnh."),
                  new Day(
                      "Tháp Bà Ponagar – Tắm bùn – TP.HCM",
                      "Sáng, trưa",
                      "Tham quan Tháp Bà Ponagar, tắm bùn khoáng nóng, mua hải sản khô ở chợ Đầm"
                          + " rồi về TP.HCM."))),
          new Tour(
              "condao",
              "Côn Đảo: Hành trình về miền đất thiêng – Bãi Đầm Trầu",
              "Viếng nghĩa trang Hàng Dương, tìm hiểu khu di tích nhà tù Côn Đảo và tận hưởng biển"
                  + " xanh, rừng nguyên sinh của hòn đảo.",
              5890000,
              1,
              0,
              "TP. Hồ Chí Minh",
              "Máy bay",
              "",
              """
              Khu di tích nhà tù Côn Đảo
              Viếng nghĩa trang Hàng Dương về đêm
              Bãi Đầm Trầu, cung đường ven biển
              Miếu bà Phi Yến""",
              FLIGHT_INCLUDES,
              EXCLUDES + "\nĐồ lễ khi viếng nghĩa trang",
              new int[] {5, 6},
              16,
              List.of(
                  new Day(
                      "TP.HCM – Côn Đảo – Khu di tích – Nghĩa trang Hàng Dương",
                      "Trưa, tối",
                      "Bay đến Côn Đảo. Tham quan khu di tích nhà tù, bảo tàng Côn Đảo. Tối viếng"
                          + " nghĩa trang Hàng Dương."),
                  new Day(
                      "Bãi Đầm Trầu – Miếu bà Phi Yến – TP.HCM",
                      "Sáng, trưa",
                      "Tắm biển bãi Đầm Trầu, tham quan miếu bà Phi Yến, mua hải sản khô và ra sân"
                          + " bay."))),
          new Tour(
              "cantho",
              "Cần Thơ: Chợ nổi Cái Răng – Cồn Sơn – Nhà cổ Bình Thủy",
              "Sông nước miền Tây: chợ nổi lúc bình minh, miệt vườn cồn Sơn và đêm trên bến Ninh"
                  + " Kiều.",
              1690000,
              1,
              10,
              "TP. Hồ Chí Minh",
              "Xe du lịch",
              "Giá tốt",
              """
              Chợ nổi Cái Răng lúc bình minh
              Miệt vườn cồn Sơn, cá lóc bay
              Nhà cổ Bình Thủy
              Du thuyền đêm trên sông Hậu""",
              BUS_INCLUDES + "\nThuyền tham quan chợ nổi",
              EXCLUDES,
              new int[] {6, 7},
              25,
              List.of(
                  new Day(
                      "TP.HCM – Cần Thơ – Nhà cổ Bình Thủy – Bến Ninh Kiều",
                      "Trưa, tối",
                      "Khởi hành buổi sáng, chiều tham quan nhà cổ Bình Thủy. Tối dạo bến Ninh"
                          + " Kiều, đi du thuyền trên sông Hậu."),
                  new Day(
                      "Chợ nổi Cái Răng – Cồn Sơn – TP.HCM",
                      "Sáng, trưa",
                      "Đi thuyền tham quan chợ nổi Cái Răng lúc bình minh, ghé lò hủ tiếu. Tham quan"
                          + " cồn Sơn, thưởng thức trái cây miệt vườn. Về TP.HCM chiều tối."))));

  static final List<Combo> COMBOS =
      List.of(
          new Combo(
              "nhatrang",
              "Combo Nha Trang 3N2Đ: Xe giường nằm + khách sạn 4 sao gần biển",
              "3 ngày 2 đêm · Xe khứ hồi + phòng · Khởi hành hằng ngày",
              "Tự do khám phá Nha Trang theo cách của bạn: xe giường nằm khứ hồi từ TP.HCM và 2"
                  + " đêm khách sạn 4 sao gần biển Trần Phú. Giá cơ sở là xe khứ hồi mỗi khách;"
                  + " phòng tính theo số phòng và số đêm trong báo giá.",
              690000,
              2,
              8,
              "Xe giường nằm",
              "Hot deal",
              """
              Xe giường nằm khứ hồi từ TP.HCM
              2 đêm khách sạn 4 sao gần biển
              Tự do lịch trình, dễ ghép thêm tour đảo""",
              """
              Vé xe giường nằm khứ hồi TP.HCM – Nha Trang
              2 đêm phòng đôi khách sạn 4 sao
              Ăn sáng tại khách sạn""",
              """
              Các bữa trưa, tối
              Vé tham quan, tour đảo
              Chi phí cá nhân""",
              "Xe đi · TP.HCM → Nha Trang",
              "Xe về · Nha Trang → TP.HCM",
              "Phòng đôi 4 sao · Nha Trang",
              950000,
              List.of(
                  new Day(
                      "TP.HCM – Nha Trang",
                      "",
                      "Xe khởi hành sáng sớm từ TP.HCM, đến Nha Trang buổi chiều và nhận phòng."),
                  new Day(
                      "Tự do khám phá Nha Trang",
                      "Sáng",
                      "Ăn sáng tại khách sạn, tự do tắm biển hoặc đặt thêm tour 4 đảo."),
                  new Day(
                      "Nha Trang – TP.HCM",
                      "Sáng",
                      "Trả phòng trước 12:00, xe đưa về TP.HCM."))),
          new Combo(
              "cantho",
              "Combo Cần Thơ 2N1Đ: Xe khứ hồi + khách sạn gần bến Ninh Kiều",
              "2 ngày 1 đêm · Xe khứ hồi + phòng · Khởi hành hằng ngày",
              "Cuối tuần ở Tây Đô: xe khứ hồi từ TP.HCM và 1 đêm khách sạn gần bến Ninh Kiều, tiện"
                  + " dậy sớm đi chợ nổi. Giá cơ sở là xe khứ hồi mỗi khách; phòng tính riêng.",
              450000,
              1,
              8,
              "Xe du lịch",
              "Tiết kiệm",
              """
              Xe khứ hồi từ TP.HCM
              Khách sạn gần bến Ninh Kiều
              Thuận tiện đi chợ nổi Cái Răng lúc bình minh""",
              """
              Vé xe khứ hồi TP.HCM – Cần Thơ
              1 đêm phòng đôi khách sạn 3 sao
              Ăn sáng tại khách sạn""",
              """
              Thuyền đi chợ nổi
              Các bữa trưa, tối
              Chi phí cá nhân""",
              "Xe đi · TP.HCM → Cần Thơ",
              "Xe về · Cần Thơ → TP.HCM",
              "Phòng đôi · Cần Thơ",
              650000,
              List.of(
                  new Day(
                      "TP.HCM – Cần Thơ",
                      "",
                      "Xe khởi hành buổi sáng, đến Cần Thơ và nhận phòng. Tối dạo bến Ninh Kiều."),
                  new Day(
                      "Chợ nổi – TP.HCM",
                      "Sáng",
                      "Dậy sớm đi chợ nổi Cái Răng (tự túc), trả phòng và lên xe về TP.HCM."))));

  public static final List<Enrichment> ORIGINALS =
      List.of(
          new Enrichment(
              "dalat",
              "COMBO",
              "Chạm vào một Đà Lạt rất khác",
              "TP. Hồ Chí Minh",
              "Xe giường nằm",
              "Bán chạy",
              """
              Săn mây Cầu Đất lúc bình minh
              Dạo rừng thông và đồi chè
              Cà phê giữa cao nguyên""",
              """
              Xe khứ hồi TP.HCM – Đà Lạt
              Tour trải nghiệm một ngày tại Đà Lạt
              Phòng đôi theo số đêm của gói (tính trong báo giá)""",
              """
              Các bữa ăn ngoài chương trình
              Chi phí cá nhân""",
              List.of(
                  new Day(
                      "TP.HCM – Đà Lạt – Trải nghiệm thành phố",
                      "Trưa",
                      "Xe đón tại TP.HCM. Đến Đà Lạt, tham gia tour trải nghiệm: hồ Xuân Hương, đồi"
                          + " chè, rừng thông. Nhận phòng nghỉ đêm."),
                  new Day(
                      "Tự do khám phá Đà Lạt",
                      "",
                      "Ngày tự do: săn mây, cà phê view thung lũng, chợ đêm Đà Lạt."),
                  new Day("Đà Lạt – TP.HCM", "", "Trả phòng, xe đưa quý khách về TP.HCM."))),
          new Enrichment(
              "dalat",
              "TOUR",
              "Một ngày khám phá Đà Lạt",
              "Đà Lạt",
              "Xe du lịch",
              "",
              """
              Hồ Xuân Hương và trung tâm Đà Lạt
              Đồi chè Cầu Đất
              Rừng thông và cà phê view thung lũng""",
              """
              Xe đưa đón trong ngày tại Đà Lạt
              Bữa trưa
              Vé tham quan theo chương trình
              Hướng dẫn viên""",
              """
              Xe liên tỉnh và phòng nghỉ
              Chi phí cá nhân""",
              List.of(
                  new Day(
                      "Khám phá Đà Lạt trong ngày",
                      "Trưa",
                      "Đón khách tại trung tâm Đà Lạt, tham quan hồ Xuân Hương, đồi chè Cầu Đất,"
                          + " rừng thông và quán cà phê view thung lũng. Kết thúc buổi chiều."))),
          new Enrichment(
              "phuquoc",
              "COMBO",
              "Đi tìm mùa hè bất tận",
              "Phú Quốc",
              "Xe đưa đón tại đảo",
              "Hot deal",
              """
              Bờ biển trong xanh phía nam đảo
              Làng chài và hải sản tươi
              Hoàng hôn Phú Quốc""",
              """
              Xe đưa đón tại đảo
              Tour trải nghiệm một ngày tại Phú Quốc
              Phòng đôi theo số đêm của gói (tính trong báo giá)""",
              """
              Vé máy bay hoặc tàu ra đảo
              Các bữa ăn ngoài chương trình
              Chi phí cá nhân""",
              List.of(
                  new Day(
                      "Đến Phú Quốc – Trải nghiệm phía nam đảo",
                      "Trưa",
                      "Xe đón tại đảo, tham gia tour trải nghiệm: bờ biển phía nam, làng chài."
                          + " Nhận phòng nghỉ đêm."),
                  new Day("Tự do tắm biển", "", "Ngày tự do tắm biển, ngắm hoàng hôn."),
                  new Day("Rời Phú Quốc", "", "Trả phòng, xe đưa quý khách ra sân bay hoặc bến tàu."))),
          new Enrichment(
              "phuquoc",
              "TOUR",
              "Một ngày khám phá Phú Quốc",
              "Phú Quốc",
              "Xe du lịch",
              "",
              """
              Bờ biển trong xanh phía nam đảo
              Làng chài truyền thống
              Hoàng hôn trên biển""",
              """
              Xe đưa đón trong ngày tại đảo
              Bữa trưa
              Hướng dẫn viên""",
              """
              Vé máy bay hoặc tàu ra đảo
              Chi phí cá nhân""",
              List.of(
                  new Day(
                      "Khám phá Phú Quốc trong ngày",
                      "Trưa",
                      "Đón khách tại khách sạn, khám phá bờ biển phía nam, làng chài và ngắm hoàng"
                          + " hôn."))),
          new Enrichment(
              "vungtau",
              "COMBO",
              "Một chút biển, một chút bình yên",
              "TP. Hồ Chí Minh",
              "Xe du lịch",
              "Tiết kiệm",
              """
              Đi bộ ven biển Bãi Sau
              Ngọn hải đăng Vũng Tàu
              Cuối tuần gần thành phố""",
              """
              Xe khứ hồi TP.HCM – Vũng Tàu
              Tour trải nghiệm một ngày tại Vũng Tàu
              Phòng đôi theo số đêm của gói (tính trong báo giá)""",
              """
              Các bữa ăn ngoài chương trình
              Chi phí cá nhân""",
              List.of(
                  new Day(
                      "TP.HCM – Vũng Tàu – Hải đăng",
                      "Trưa",
                      "Xe đón tại TP.HCM, đến Vũng Tàu tham gia tour trải nghiệm: hải đăng, đường"
                          + " ven biển. Nhận phòng nghỉ đêm."),
                  new Day("Vũng Tàu – TP.HCM", "", "Tự do tắm biển buổi sáng, trả phòng và về TP.HCM."))),
          new Enrichment(
              "vungtau",
              "TOUR",
              "Một ngày khám phá Vũng Tàu",
              "Vũng Tàu",
              "Xe du lịch",
              "",
              """
              Ngọn hải đăng Vũng Tàu
              Đường đi bộ ven biển
              Hải sản địa phương""",
              """
              Xe đưa đón trong ngày tại Vũng Tàu
              Bữa trưa
              Hướng dẫn viên""",
              """
              Xe liên tỉnh và phòng nghỉ
              Chi phí cá nhân""",
              List.of(
                  new Day(
                      "Khám phá Vũng Tàu trong ngày",
                      "Trưa",
                      "Tham quan ngọn hải đăng, đi bộ ven biển và thưởng thức hải sản địa"
                          + " phương."))),
          new Enrichment("dalat", "ROOM", null, "Đà Lạt", "Tự túc", "", "", "", "", List.of()),
          new Enrichment("phuquoc", "ROOM", null, "Phú Quốc", "Tự túc", "", "", "", "", List.of()),
          new Enrichment("vungtau", "ROOM", null, "Vũng Tàu", "Tự túc", "", "", "", "", List.of()),
          new Enrichment(
              "phuquoc", "BUS", null, "Phú Quốc", "Xe đưa đón tại đảo", "", "", "", "", List.of()));

  private static final String[] WEEKDAY_NAMES = {
    "thứ Hai", "thứ Ba", "thứ Tư", "thứ Năm", "thứ Sáu", "thứ Bảy", "Chủ nhật"
  };

  /** "4 ngày 3 đêm · Khởi hành thứ Năm, thứ Bảy hằng tuần". */
  static String subtitle(int nights, int[] weekdays) {
    String length = nights == 0 ? "Trong ngày" : (nights + 1) + " ngày " + nights + " đêm";
    if (weekdays.length == 0) return length + " · Khởi hành hằng ngày";
    var names = new StringJoiner(", ");
    for (int w : weekdays) names.add(WEEKDAY_NAMES[w - 1]);
    return length + " · Khởi hành " + names + " hằng tuần";
  }

  static final int SCHEDULE_DAYS = 150;

  public static void seed(Connection c) throws SQLException {
    LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
    for (var d : DESTINATIONS)
      update(
          c,
          "INSERT INTO destinations(code,name,region,tagline,image_key,sort_order) VALUES (?,?,?,?,?,?)",
          d.code(),
          d.name(),
          d.region(),
          d.tagline(),
          d.code(),
          d.sortOrder());
    for (var t : TOURS) {
      String name = name(t.dest());
      long offer =
          insertOffer(
              c, t.title(), "TOUR", t.dest(), t.description(), subtitle(t.nights(), t.weekdays()),
              t.price(), t.nights(), t.discount(), t.departure(), t.transport(), t.badge(),
              t.highlights(), t.includes(), t.excludes());
      long seats = insertResource(c, "Chỗ tour · " + name + " " + (t.nights() + 1) + "N", "TOUR", t.dest(), 1, 0);
      component(c, offer, seats, 0, 1, "GUEST");
      schedule(c, seats, today, t.weekdays(), t.seats());
      itinerary(c, offer, t.days());
    }
    for (var k : COMBOS) {
      long offer =
          insertOffer(
              c, k.title(), "COMBO", k.dest(), k.description(), k.subtitle(), k.busPrice(),
              k.nights(), k.discount(), "TP. Hồ Chí Minh", k.transport(), k.badge(),
              k.highlights(), k.includes(), k.excludes());
      long out = insertResource(c, k.outbound(), "BUS", k.dest(), 1, 0);
      long back = insertResource(c, k.inbound(), "BUS", k.dest(), 1, 0);
      long room = insertResource(c, k.room(), "ROOM", k.dest(), 2, k.nightly());
      component(c, offer, out, 0, 1, "GUEST");
      component(c, offer, back, k.nights(), 1, "GUEST");
      component(c, offer, room, 0, k.nights(), "ROOM");
      schedule(c, out, today, new int[0], 30);
      schedule(c, back, today, new int[0], 30);
      schedule(c, room, today, new int[0], 12);
      itinerary(c, offer, k.days());
    }
    for (var e : ORIGINALS) enrich(c, e);
  }

  private static String name(String code) {
    return DESTINATIONS.stream().filter(d -> d.code().equals(code)).findFirst().orElseThrow().name();
  }

  private static long insertOffer(
      Connection c,
      String title,
      String kind,
      String dest,
      String description,
      String subtitle,
      int price,
      int nights,
      int discount,
      String departure,
      String transport,
      String badge,
      String highlights,
      String includes,
      String excludes)
      throws SQLException {
    return insert(
        c,
        "INSERT INTO offers(title,kind,destination,description,subtitle,image_key,price,nights,"
            + "discount_percent,active,child_percent,infant_percent,departure,transport,badge,"
            + "highlights,includes,excludes) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
        title,
        kind,
        dest,
        description,
        subtitle,
        dest,
        BigDecimal.valueOf(price),
        nights,
        discount,
        true,
        75,
        0,
        departure,
        transport,
        badge,
        highlights,
        includes,
        excludes);
  }

  private static long insertResource(
      Connection c, String name, String kind, String dest, int capacity, int nightly)
      throws SQLException {
    return insert(
        c,
        "INSERT INTO resources(name,kind,destination,capacity_per_unit,nightly_price) VALUES (?,?,?,?,?)",
        name,
        kind,
        dest,
        capacity,
        BigDecimal.valueOf(nightly));
  }

  private static void component(
      Connection c, long offer, long resource, int offset, int days, String basis)
      throws SQLException {
    update(
        c,
        "INSERT INTO components(offer_id,resource_id,day_offset,duration_days,basis) VALUES (?,?,?,?,?)",
        offer,
        resource,
        offset,
        days,
        basis);
  }

  /** Stock from tomorrow for SCHEDULE_DAYS days, only on the given weekdays (all when empty). */
  private static void schedule(Connection c, long resource, LocalDate today, int[] weekdays, int capacity)
      throws SQLException {
    try (var s =
        c.prepareStatement(
            "INSERT INTO stocks(resource_id,service_date,capacity,reserved) VALUES (?,?,?,0)")) {
      for (int i = 1; i <= SCHEDULE_DAYS; i++) {
        LocalDate day = today.plusDays(i);
        int weekday = day.getDayOfWeek().getValue();
        if (weekdays.length > 0 && Arrays.stream(weekdays).noneMatch(w -> w == weekday)) continue;
        s.setLong(1, resource);
        s.setObject(2, day);
        s.setInt(3, capacity);
        s.addBatch();
      }
      s.executeBatch();
    }
  }

  private static void itinerary(Connection c, long offer, List<Day> days) throws SQLException {
    for (int i = 0; i < days.size(); i++)
      update(
          c,
          "INSERT INTO itinerary_days(offer_id,day_no,title,meals,body) VALUES (?,?,?,?,?)",
          offer,
          i + 1,
          days.get(i).title(),
          days.get(i).meals(),
          days.get(i).body());
  }

  /** Fills in the new columns of an offer created before V8; absent offers are skipped. */
  private static void enrich(Connection c, Enrichment e) throws SQLException {
    var ids = new ArrayList<Long>();
    String where = "destination=? AND kind=?" + (e.title() == null ? "" : " AND title=?");
    try (var s = c.prepareStatement("SELECT id FROM offers WHERE " + where)) {
      s.setString(1, e.dest());
      s.setString(2, e.kind());
      if (e.title() != null) s.setString(3, e.title());
      try (var r = s.executeQuery()) {
        while (r.next()) ids.add(r.getLong(1));
      }
    }
    for (long id : ids) {
      update(
          c,
          "UPDATE offers SET departure=?,transport=?,badge=?,highlights=?,includes=?,excludes=? WHERE id=?",
          e.departure(),
          e.transport(),
          e.badge(),
          e.highlights(),
          e.includes(),
          e.excludes(),
          id);
      itinerary(c, id, e.days());
    }
  }

  private static void bind(PreparedStatement s, Object... args) throws SQLException {
    for (int i = 0; i < args.length; i++) {
      Object a = args[i];
      if (a instanceof Boolean b) s.setBoolean(i + 1, b);
      else s.setObject(i + 1, a);
    }
  }

  private static void update(Connection c, String sql, Object... args) throws SQLException {
    try (var s = c.prepareStatement(sql)) {
      bind(s, args);
      s.executeUpdate();
    }
  }

  private static long insert(Connection c, String sql, Object... args) throws SQLException {
    try (var s = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
      bind(s, args);
      s.executeUpdate();
      try (var keys = s.getGeneratedKeys()) {
        keys.next();
        return keys.getLong(1);
      }
    }
  }
}
