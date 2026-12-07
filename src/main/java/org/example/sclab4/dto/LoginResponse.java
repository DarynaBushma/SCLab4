package org.example.sclab4.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record LoginResponse(
        @JsonProperty("access_token") String accessToken,
        @JsonProperty("token_type") String tokenType,
        @JsonProperty("user_id") Long userId,
        String username,
        List<String> roles
) {
}
