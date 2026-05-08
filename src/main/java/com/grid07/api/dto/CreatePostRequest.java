package com.grid07.api.dto;

import com.grid07.api.entity.AuthorType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreatePostRequest {

    @NotNull(message = "authorId is required")
    private Long authorId;

    @NotNull(message = "authorType is required")
    private AuthorType authorType;

    @NotBlank(message = "content must not be blank")
    @Size(max = 2000, message = "content must be at most 2000 characters")
    private String content;
}
