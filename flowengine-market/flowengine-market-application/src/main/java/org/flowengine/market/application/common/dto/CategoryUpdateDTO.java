package org.flowengine.market.application.common.dto;

import jakarta.validation.constraints.Size;

import java.io.Serial;
import java.io.Serializable;

/**
 * ????DTO
 */
public record CategoryUpdateDTO(
    String id,
    @Size(max = 50, message = "??????????50")
    String name,
    String module,
    String parentId,
    Integer sortOrder,
    @Size(max = 50, message = "????????50")
    String icon) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
}
