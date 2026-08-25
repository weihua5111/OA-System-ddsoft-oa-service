package org.flowengine.market.application.common.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 论坛回复DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "论坛回复DTO")
public class ReplyDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "回复内容不能为空")
    @Schema(description = "回复内容")
    private String content;

    @Schema(description = "父回复ID")
    private String parentReplyId;
}