package vn.uehvivu.service;

import java.nio.charset.StandardCharsets;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.uehvivu.domain.Account;
import vn.uehvivu.repository.AccountRepository;

@Service
public class AccountService {
  private final AccountRepository accounts;
  private final PasswordEncoder encoder;

  public AccountService(AccountRepository a, PasswordEncoder e) {
    accounts = a;
    encoder = e;
  }

  /** At least 10 characters and at most 72 bytes, the limit of BCrypt. */
  public static boolean validPassword(String password) {
    return password != null
        && password.length() >= 10
        && password.getBytes(StandardCharsets.UTF_8).length <= 72;
  }

  public Account find(String email) {
    return accounts.findByEmail(email).orElseThrow(() -> new Problem(401, "Vui lòng đăng nhập"));
  }

  @Transactional
  public Account updateProfile(String email, String fullName, String phone) {
    var account = find(email);
    String name = fullName == null ? "" : fullName.trim();
    String tel = phone == null ? "" : phone.trim();
    if (name.isEmpty() || name.length() > 100) throw new Problem(400, "Họ tên từ 1 đến 100 ký tự.");
    if (!tel.isEmpty() && !tel.matches("[+0-9 ()-]{9,25}"))
      throw new Problem(400, "Số điện thoại gồm 9–25 ký tự: chữ số, khoảng trắng, + ( ) -.");
    account.fullName = name;
    account.phone = tel.isEmpty() ? null : tel;
    return accounts.save(account);
  }

  @Transactional
  public void changePassword(String email, String current, String next, String confirm) {
    var account = find(email);
    if (current == null || !encoder.matches(current, account.password))
      throw new Problem(400, "Mật khẩu hiện tại chưa đúng.");
    if (!validPassword(next))
      throw new Problem(400, "Mật khẩu mới cần ít nhất 10 ký tự và không quá 72 byte.");
    if (!next.equals(confirm)) throw new Problem(400, "Hai lần nhập mật khẩu mới không khớp.");
    if (encoder.matches(next, account.password))
      throw new Problem(400, "Mật khẩu mới phải khác mật khẩu hiện tại.");
    account.password = encoder.encode(next);
    accounts.save(account);
  }
}
