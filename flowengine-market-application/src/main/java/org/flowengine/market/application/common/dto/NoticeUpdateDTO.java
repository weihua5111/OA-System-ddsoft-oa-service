package org.flowengine.market.application.common.dto;

import jakarta.validation.constraints.Size;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ????DTO
 */
public record NoticeUpdateDTO(
    String id,
    @Size(max = 200, message = "??????????200")
    String title,
    String content,
    String type,
    LocalDateTime publishTime,
    String status) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
}
