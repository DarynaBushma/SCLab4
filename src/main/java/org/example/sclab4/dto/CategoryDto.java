package org.example.sclab4.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record CategoryDto(
        Long id,
        String name,
        @JsonProperty("is_global") boolean global,
        @JsonProperty("user_id") Long userId
) {
}
