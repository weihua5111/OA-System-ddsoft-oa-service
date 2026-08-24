package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 任务报告 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "任务报告DTO")
public class OaTaskReportDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "报告ID")
    private Long id;

    @Schema(description = "任务ID")
    private String taskId;

    @Schema(description = "报告内容")
    private String content;

    @Schema(description = "完成度百分比")
    private Integer completionRate;
}
