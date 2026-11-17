package vn.uehvivu.web;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class Dtos {
  public record TravelerUpdate(@NotNull @Size(max=40) List<@jakarta.validation.Valid TravelerInput> travelers) {}
  public record BookingFilter(
      String text,
      String status,
      String payment,
      LocalDate from,
      LocalDate to,
      boolean samples,
      boolean byStartDate) {}

  /** ageGroup: ADULT (12+), CHILD (2–11) or INFANT (under 2). */
  public record TravelerInput(
      @NotBlank @Size(max = 100) String fullName,
      @NotNull @Pattern(regexp = "ADULT|CHILD|INFANT") String ageGroup) {}

  /** travelers is the whole group; each line may use up to that many people of each age group. */
  public record CartInput(
      @NotEmpty @Size(max = 10) List<@jakarta.validation.Valid Selection> items,
      @NotBlank @Size(max = 100) String contactName,
      @NotBlank @Pattern(regexp = "[+0-9 ()-]{9,25}") String phone,
      @NotBlank @Pattern(regexp = "[a-zA-Z0-9-]{16,64}") String requestKey,
      @NotNull @Size(max = 40) List<@jakarta.validation.Valid TravelerInput> travelers,
      @Email @Size(max = 254) String email) {
    public CartInput(List<Selection> items, String contactName, String phone, String requestKey,
        List<TravelerInput> travelers) {
      this(items, contactName, phone, requestKey, travelers, null);
    }
  }

  public record CartQuoteInput(
      @NotEmpty @Size(max = 10) List<@jakarta.validation.Valid Selection> items) {}

  public record CartQuote(List<Quote> items, BigDecimal total, boolean available) {}

  public record ResourceInput(
      @NotBlank @Size(max = 140) String name,
      @NotNull @Pattern(regexp = "TOUR|BUS|ROOM") String kind,
      @NotBlank @Size(max = 30) String destination,
      @Min(1) @Max(20) int capacityPerUnit,
      @NotNull @DecimalMin("0") @DecimalMax("100000000") BigDecimal nightlyPrice) {}

  public record StockRangeInput(
      @NotNull Long resourceId,
      @NotNull @FutureOrPresent LocalDate from,
      @NotNull @FutureOrPresent LocalDate to,
      @Min(0) @Max(10000) int capacity) {}

  /**
   * guests are the people who take a seat or bed (adults + children); children is how many of them
   * are 2–11; infants (under 2) come on top and take no seat. endDate is the check-out day and only
   * applies to room offers; null means the default stay.
   */
  public record Selection(
      @NotNull Long offerId,
      @NotNull @FutureOrPresent LocalDate date,
      @Min(1) @Max(20) int guests,
      @Min(1) @Max(10) int rooms,
      @FutureOrPresent LocalDate endDate,
      @Min(0) @Max(19) int children,
      @Min(0) @Max(10) int infants) {
    public Selection(Long offerId, LocalDate date, int guests, int rooms) {
      this(offerId, date, guests, rooms, null, 0, 0);
    }

    public Selection(Long offerId, LocalDate date, int guests, int rooms, LocalDate endDate) {
      this(offerId, date, guests, rooms, endDate, 0, 0);
    }
  }

  public record CreateBooking(
      @NotNull Long offerId,
      @NotNull @FutureOrPresent LocalDate date,
      @Min(1) @Max(20) int guests,
      @Min(1) @Max(10) int rooms,
      @NotBlank @Size(max = 100) String contactName,
      @Pattern(regexp = "[+0-9 ()-]{9,25}") @NotBlank String phone,
      @NotBlank @Pattern(regexp = "[a-zA-Z0-9-]{16,64}") String requestKey,
      @FutureOrPresent LocalDate endDate,
      @Min(0) @Max(19) int children,
      @Min(0) @Max(10) int infants,
      @NotNull @Size(max = 40) List<@jakarta.validation.Valid TravelerInput> travelers,
      @Email @Size(max = 254) String email) {
    public CreateBooking(Long offerId, LocalDate date, int guests, int rooms, String contactName,
        String phone, String requestKey, LocalDate endDate, int children, int infants,
        List<TravelerInput> travelers) {
      this(offerId, date, guests, rooms, contactName, phone, requestKey, endDate, children, infants,
          travelers, null);
    }
  }

  public record Quote(
      Long offerId,
      String title,
      BigDecimal subtotal,
      BigDecimal discount,
      BigDecimal total,
      boolean available,
      List<String> details,
      int nights) {}

  /** slug may be blank: it is then generated from the title. */
  public record PostInput(
      @NotBlank @Size(max = 160) String title,
      @Size(max = 80) String slug,
      @NotBlank @Size(max = 300) String summary,
      @NotBlank @Size(max = 4000) String body,
      @NotBlank @Size(max = 20) String imageKey,
      boolean published) {}

  public record FaqInput(
      @NotBlank @Size(max = 300) String question,
      @NotBlank @Size(max = 2000) String answer,
      @Min(0) @Max(9999) int sortOrder,
      boolean published) {}

  /** Sets (price) or clears (price null) the nightly rate for the chosen weekdays (1=Mon..7=Sun). */
  public record RoomRateInput(
      @NotNull Long resourceId,
      @NotNull @FutureOrPresent LocalDate from,
      @NotNull @FutureOrPresent LocalDate to,
      @DecimalMin("0") @DecimalMax("100000000") BigDecimal price,
      @NotEmpty @Size(max = 7) List<@NotNull @Min(1) @Max(7) Integer> weekdays) {}

  public record OfferInput(
      @NotBlank @Size(max = 140) String title,
      @Pattern(regexp = "TOUR|BUS|ROOM|COMBO") @NotNull String kind,
      @NotBlank @Size(max = 30) String destination,
      @NotBlank @Size(max = 3000) String description,
      @NotBlank @Size(max = 160) String subtitle,
      @NotNull @DecimalMin("1000") @DecimalMax("100000000") BigDecimal price,
      @Min(0) @Max(7) int nights,
      @Min(0) @Max(20) int discountPercent,
      boolean active,
      @NotNull @Min(0) @Max(100) Integer childPercent,
      @NotNull @Min(0) @Max(100) Integer infantPercent,
      @Size(max = 60) String departure,
      @Size(max = 40) String transport,
      @Size(max = 30) String badge,
      @Size(max = 1000) String highlights,
      @Size(max = 1500) String includes,
      @Size(max = 1000) String excludes,
      @Size(max = 120) String operatorName,
      @Size(max = 240) String pickupPoint,
      @Size(max = 240) String dropoffPoint,
      @Pattern(regexp = "^$|(?:[01]\\d|2[0-3]):[0-5]\\d") String departureTime,
      @Pattern(regexp = "^$|(?:[01]\\d|2[0-3]):[0-5]\\d") String arrivalTime,
      @Size(max = 500) String baggagePolicy) {
    public OfferInput(
        String title,
        String kind,
        String destination,
        String description,
        String subtitle,
        BigDecimal price,
        int nights,
        int discountPercent,
        boolean active,
        Integer childPercent,
        Integer infantPercent) {
      this(
          title,
          kind,
          destination,
          description,
          subtitle,
          price,
          nights,
          discountPercent,
          active,
          childPercent,
          infantPercent,
          "TP. Hồ Chí Minh",
          "Xe du lịch",
          "",
          "",
          "",
          "",
          "",
          "",
          "",
          "",
          "",
          "");
    }
  }

  public record ItineraryInput(
      @Min(1) @Max(30) int dayNo,
      @NotBlank @Size(max = 160) String title,
      @Size(max = 60) String meals,
      @NotBlank @Size(max = 2000) String body) {}

  public record ComponentInput(
      @NotNull Long resourceId,
      @Min(0) @Max(7) int dayOffset,
      @Min(1) @Max(7) int durationDays,
      @Pattern(regexp = "GUEST|ROOM") @NotNull String basis) {}

  public record StockInput(
      @NotNull Long resourceId,
      @NotNull @FutureOrPresent LocalDate date,
      @Min(0) @Max(10000) int capacity) {}

  public record PaymentInput(
      @Pattern(regexp = "SUCCESS|FAILURE") @NotNull String outcome,
      @Pattern(regexp = "[a-zA-Z0-9-]{16,64}") @NotBlank String eventKey) {}
}
