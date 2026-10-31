package vn.uehvivu;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import vn.uehvivu.service.BankTransfer;
import vn.uehvivu.domain.Booking;
import java.math.BigDecimal;
class BankTransferTest {
 @Test void missingOrInvalidConfigurationDisablesQr(){
  assertFalse(new BankTransfer("","","").ready());
  assertFalse(new BankTransfer("../bad","123456789","Test").ready());
  assertTrue(new BankTransfer("","","").details(new Booking()).isEmpty());
 }
 @Test void qrUsesServerTotalAndEncodedReference(){
  var b=new Booking();b.reference="UV123";b.total=new BigDecimal("1250000.00");
  var details=new BankTransfer("VCB","123456789","NGUYEN VAN A").details(b);
  assertEquals("UEHVIVU UV123",details.get("note"));
  assertTrue(details.get("url").contains("amount=1250000&addInfo=UEHVIVU+UV123&accountName=NGUYEN+VAN+A"));
 }
}
