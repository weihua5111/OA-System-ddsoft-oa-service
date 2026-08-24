package org.flowengine.adapter.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 未读数量 DTO
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
@Data
@Schema(description = "未读数量响应")
public class UnreadCountDTO {

    @Schema(description = "未读数量")
    private Integer count;

    @Schema(description = "总数（字符串形式）")
    private String total;
}