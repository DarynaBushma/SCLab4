package org.example.sclab4.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

public record AccountDto(
        Long id,
        @JsonProperty("user_id") Long userId,
        BigDecimal balance
) {
}
