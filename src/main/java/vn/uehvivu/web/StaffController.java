package vn.uehvivu.web;

import java.security.Principal;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import vn.uehvivu.service.StaffService;

/** Administrators add staff accounts, lock them and reset their passwords. One-time passwords are shown once, here. */
@RestController
@RequestMapping("/api/v1/admin/staff")
public class StaffController {
  private final StaffService staff;

  public StaffController(StaffService staff) {
    this.staff = staff;
  }

  public record NewMember(String fullName, String email, String phone, String role) {}

  public record LockInput(boolean locked) {}

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, String> add(@RequestBody NewMember in, Principal p) {
    return Map.of("password", staff.add(in.fullName(), in.email(), in.phone(), in.role(), p.getName()));
  }

  @PatchMapping("/{id}")
  public Map<String, Boolean> lock(@PathVariable long id, @RequestBody LockInput in, Principal p) {
    staff.setLocked(id, in.locked(), p.getName());
    return Map.of("locked", in.locked());
  }

  @PostMapping("/{id}/password-resets")
  public Map<String, String> resetPassword(@PathVariable long id, Principal p) {
    return Map.of("password", staff.resetPassword(id, p.getName()));
  }
}
