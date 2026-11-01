package vn.uehvivu.web;

import java.security.Principal;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.uehvivu.service.AdminCustomerService;

@RestController
@RequestMapping("/api/v1/admin/customers")
public class AdminCustomerController {
  private final AdminCustomerService customers;

  public AdminCustomerController(AdminCustomerService customers) {
    this.customers = customers;
  }

  public record LockInput(boolean locked) {}

  @PatchMapping("/{id}")
  public Map<String, Boolean> lock(@PathVariable long id, @RequestBody LockInput in, Principal p) {
    customers.setLocked(id, in.locked(), p.getName());
    return Map.of("locked", in.locked());
  }
}
