package vn.uehvivu.service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import vn.uehvivu.domain.Booking;

@Component
public class BankTransfer {
 private final String bank, account, name;
 public BankTransfer(@Value("${app.bank-transfer.bank-id:}") String bank,
     @Value("${app.bank-transfer.account-number:}") String account,
     @Value("${app.bank-transfer.account-name:}") String name) {
  this.bank=bank.trim();this.account=account.trim();this.name=name.trim();
 }
 public boolean ready(){return bank.matches("[A-Za-z0-9]{2,20}") && account.matches("[0-9]{6,19}") && !name.isBlank();}
 private String enc(String value){return URLEncoder.encode(value,StandardCharsets.UTF_8);}
 public Map<String,String> details(Booking b){
  if(!ready())return Map.of();
  String note="UEHVIVU "+b.reference;
  String url="https://img.vietqr.io/image/"+bank+"-"+account+"-compact2.png?amount="+b.total.toBigIntegerExact()+"&addInfo="+enc(note)+"&accountName="+enc(name);
  return Map.of("bank",bank,"account",account,"name",name,"note",note,"url",url);
 }
}
