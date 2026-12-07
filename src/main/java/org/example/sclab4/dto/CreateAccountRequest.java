package org.example.sclab4.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMin;
import java.math.BigDecimal;

public record CreateAccountRequest(
        @JsonProperty("user_id")
        Long userId,
        @DecimalMin(value = "0.00", message = "balance must not be negative")
        BigDecimal balance
) {
}
