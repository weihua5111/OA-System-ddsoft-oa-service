package org.flowengine.market.application.common.dto;

import jakarta.validation.constraints.NotBlank;

import java.io.Serial;
import java.io.Serializable;

/**
 * ????DTO
 */
public record ReplyCreateDTO(
    @NotBlank(message = "??ID????")
    String postId,
    @NotBlank(message = "????????")
    String content) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
}
