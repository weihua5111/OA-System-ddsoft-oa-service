package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 工作专栏查询 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "工作专栏查询DTO")
public class WorkSpecialQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "关键词")
    private String keyword;

    @Schema(description = "状态")
    private Integer status;
}