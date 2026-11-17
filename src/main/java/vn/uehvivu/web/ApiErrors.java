package vn.uehvivu.web;

import jakarta.validation.ConstraintViolationException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.*;
import org.springframework.http.*;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import vn.uehvivu.service.Problem;

@RestControllerAdvice(assignableTypes = {ApiController.class, OfferImageController.class, ChatController.class, ReviewController.class, BookingNoteController.class, AdminCustomerController.class, StaffController.class})
public class ApiErrors {
  private static final Logger log = LoggerFactory.getLogger(ApiErrors.class);
  private static final Map<String, String> FIELD_LABELS =
      Map.ofEntries(
          Map.entry("title", "Tên dịch vụ"), Map.entry("kind", "Loại dịch vụ"),
          Map.entry("destination", "Điểm đến"), Map.entry("description", "Mô tả"),
          Map.entry("subtitle", "Mô tả ngắn"), Map.entry("price", "Giá"),
          Map.entry("date", "Ngày bắt đầu"), Map.entry("endDate", "Ngày kết thúc"),
          Map.entry("from", "Từ ngày"), Map.entry("to", "Đến ngày"),
          Map.entry("guests", "Số khách"), Map.entry("rooms", "Số phòng"),
          Map.entry("children", "Số trẻ em"), Map.entry("infants", "Số em bé"),
          Map.entry("contactName", "Người liên hệ"), Map.entry("phone", "Số điện thoại"),
          Map.entry("fullName", "Họ và tên"), Map.entry("travelers", "Danh sách hành khách"),
          Map.entry("capacity", "Sức chứa"), Map.entry("resourceId", "Tài nguyên"),
          Map.entry("question", "Câu hỏi"), Map.entry("answer", "Câu trả lời"),
          Map.entry("body", "Nội dung"), Map.entry("summary", "Tóm tắt"),
          Map.entry("rating", "Số sao"));

  @ExceptionHandler(Problem.class)
  ResponseEntity<?> problem(Problem e) {
    return error(e.status, e.getMessage(), null, Map.of());
  }

  @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
  ResponseEntity<?> uploadTooLarge(Exception e) {
    return error(413, "Ảnh vượt dung lượng cho phép. Vui lòng chọn JPG hoặc PNG tối đa 5 MB.", null, Map.of());
  }

  @ExceptionHandler(org.springframework.web.multipart.support.MissingServletRequestPartException.class)
  ResponseEntity<?> missingUpload(Exception e) {
    return error(400, "Vui lòng chọn ảnh để tải lên.", null, Map.of());
  }

  @ExceptionHandler({
    MethodArgumentNotValidException.class,
    BindException.class,
    ConstraintViolationException.class,
    org.springframework.http.converter.HttpMessageNotReadableException.class,
    org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,
    org.springframework.web.bind.MissingServletRequestParameterException.class
  })
  ResponseEntity<?> invalid(Exception e) {
    String message = "Thông tin không hợp lệ. Vui lòng kiểm tra các trường và ngày đặt.";
    String field = null;
    Map<String, String> errors = new LinkedHashMap<>();
    if (e instanceof MethodArgumentNotValidException validation && validation.getBindingResult().hasFieldErrors()) {
      for (FieldError item : validation.getBindingResult().getFieldErrors())
        errors.putIfAbsent(item.getField(), validationMessage(item));
      field = errors.keySet().iterator().next();
      message = errors.get(field);
    } else if (e instanceof BindException validation && validation.getBindingResult().hasFieldErrors()) {
      for (FieldError item : validation.getBindingResult().getFieldErrors())
        errors.putIfAbsent(item.getField(), validationMessage(item));
      field = errors.keySet().iterator().next();
      message = errors.get(field);
    } else if (e instanceof ConstraintViolationException validation && !validation.getConstraintViolations().isEmpty()) {
      var error = validation.getConstraintViolations().iterator().next();
      field = lastPart(error.getPropertyPath().toString());
      message = label(field) + " không hợp lệ: " + error.getMessage();
      errors.put(field, message);
    } else if (e instanceof org.springframework.web.method.annotation.MethodArgumentTypeMismatchException mismatch) {
      field = mismatch.getName();
      message = label(field) + " không đúng định dạng.";
      errors.put(field, message);
    } else if (e instanceof org.springframework.web.bind.MissingServletRequestParameterException missing) {
      field = missing.getParameterName();
      message = "Vui lòng nhập " + label(field).toLowerCase() + ".";
      errors.put(field, message);
    }
    return error(400, message, field, errors);
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  ResponseEntity<?> conflict(Exception e) {
    return error(409, "Dữ liệu đã tồn tại hoặc xung đột. Vui lòng tải lại và kiểm tra đơn của bạn.", null, Map.of());
  }

  @ExceptionHandler(PessimisticLockingFailureException.class)
  ResponseEntity<?> busy(Exception e) {
    return error(409, "Dịch vụ đang được đặt đồng thời. Vui lòng thử lại.", null, Map.of());
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<?> unexpected(Exception e) {
    log.error("Unhandled API error", e);
    return error(500, "Hệ thống đang bận. Vui lòng thử lại sau ít phút.", null, Map.of());
  }

  private static ResponseEntity<?> error(int status, String message, String field, Map<String, String> errors) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("status", status);
    body.put("message", message);
    if (field != null) body.put("field", field);
    if (!errors.isEmpty()) body.put("errors", errors);
    return ResponseEntity.status(status).body(body);
  }

  private static String validationMessage(FieldError error) {
    String name = label(error.getField());
    return switch (error.getCode() == null ? "" : error.getCode()) {
      case "NotBlank", "NotEmpty", "NotNull" -> "Vui lòng nhập " + name.toLowerCase() + ".";
      case "Size" -> name + " có độ dài không hợp lệ.";
      case "Min", "DecimalMin" -> name + " nhỏ hơn giá trị cho phép.";
      case "Max", "DecimalMax" -> name + " lớn hơn giá trị cho phép.";
      case "FutureOrPresent" -> name + " không được nằm trong quá khứ.";
      case "Pattern" -> name + " không đúng định dạng.";
      default -> name + " không hợp lệ.";
    };
  }

  private static String label(String field) {
    return FIELD_LABELS.getOrDefault(lastPart(field), "Thông tin này");
  }

  private static String lastPart(String path) {
    int dot = path.lastIndexOf('.');
    return dot < 0 ? path : path.substring(dot + 1).replaceAll("\\[.*]$", "");
  }
}
