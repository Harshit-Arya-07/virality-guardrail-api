package com.grid07.api.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LikePostRequest {

    @NotNull(message = "userId is required")
    private Long userId;
}
