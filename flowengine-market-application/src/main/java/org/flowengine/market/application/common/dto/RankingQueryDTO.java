package org.flowengine.market.application.common.dto;

import jakarta.validation.constraints.NotBlank;

import java.io.Serial;
import java.io.Serializable;

/**
 * ?????DTO
 */
public record RankingQueryDTO(
    @NotBlank(message = "???????")
    String module,
    String type,
    String period,
    Integer limit) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public RankingQueryDTO {
        if (period == null) {
            period = "all";
        }
        if (limit == null) {
            limit = 10;
        }
    }
}
