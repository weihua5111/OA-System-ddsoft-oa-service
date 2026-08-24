package org.flowengine.market.application.common.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * ??????DTO
 */
@Data
public class ForumPostCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "????????")
    private String title;

    @NotBlank(message = "????????")
    private String content;

    @NotBlank(message = "???????")
    private String category;
}
