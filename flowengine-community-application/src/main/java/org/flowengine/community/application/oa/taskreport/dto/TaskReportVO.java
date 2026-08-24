package org.flowengine.community.application.oa.taskreport.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 任务汇报 VO
 */
@Data
@Schema(description = "任务汇报")
public class TaskReportVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "汇报ID")
    private Long id;

    @Schema(description = "任务ID")
    private Long taskId;

    @Schema(description = "汇报人ID")
    private String createUserId;

    @Schema(description = "汇报人名称")
    private String createUserName;

    @Schema(description = "汇报内容")
    private String content;

    @Schema(description = "附件")
    private String attachment;

    @Schema(description = "点赞数")
    private Integer likeNum;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}