package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 轻量任务查询 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "轻量任务查询DTO")
public class TaskMiniQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "关键词")
    private String keyword;

    @Schema(description = "状态")
    private Integer status;

    @Schema(description = "执行人ID")
    private String executorId;

    @Schema(description = "优先级")
    private Integer priority;

    @Schema(description = "关联类型")
    private String relatedType;

    @Schema(description = "类型")
    private String type;

    @Schema(description = "标签")
    private String label;

    @Schema(description = "项目ID")
    private String projectId;

    @Schema(description = "开始创建日期")
    private java.time.LocalDateTime beginCreateDate;

    @Schema(description = "结束创建日期")
    private java.time.LocalDateTime endCreateDate;

    @Schema(description = "开始截止日期")
    private java.time.LocalDateTime beginDeadline;

    @Schema(description = "结束截止日期")
    private java.time.LocalDateTime endDeadline;

    @Schema(description = "页码")
    private Integer pageNo;

    @Schema(description = "页大小")
    private Integer pageSize;
}