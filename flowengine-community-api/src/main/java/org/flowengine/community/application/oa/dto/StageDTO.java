package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 项目阶段 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "项目阶段DTO")
public class StageDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "阶段ID")
    private Long id;

    @Schema(description = "阶段名称")
    private String name;

    @Schema(description = "开始时间")
    private java.time.LocalDateTime startTime;

    @Schema(description = "结束时间")
    private java.time.LocalDateTime endTime;

    @Schema(description = "完成度")
    private Integer completion;
}