package vn.hq.checkin;

import java.time.Instant;
import jakarta.validation.constraints.*;

// TODO(contract) Public request schema awaits team confirmation.
record Visit(@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{1,128}") String tourId,
             @NotBlank @Pattern(regexp="[A-Za-z0-9_-]{1,128}") String questId,
             @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
             @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude,
             @NotNull @PositiveOrZero Double accuracy, @NotNull Instant capturedAt) {}
