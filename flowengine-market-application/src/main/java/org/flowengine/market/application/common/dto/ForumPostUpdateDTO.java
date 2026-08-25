package org.flowengine.market.application.common.dto;

import jakarta.validation.constraints.Size;

import java.io.Serial;
import java.io.Serializable;

/**
 * ??????DTO
 */
public record ForumPostUpdateDTO(
    String id,
    @Size(max = 200, message = "??????????200")
    String title,
    String content,
    String category,
    String isEssence,
    @Size(max = 500, message = "????????500")
    String tags) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
}
