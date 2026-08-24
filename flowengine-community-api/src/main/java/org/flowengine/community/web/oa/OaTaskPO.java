package org.flowengine.community.web.oa;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * OA任务 PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "OA任务PO")
public class OaTaskPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "任务ID")
    private Long id;

    @Schema(description = "标题")
    private String title;

    @Schema(description = "备注")
    private String memo;

    @Schema(description = "优先级")
    private String priority;

    @Schema(description = "紧急程度")
    private String emergenry;

    @Schema(description = "类型")
    private String type;

    @Schema(description = "工时")
    private Integer workHour;

    @Schema(description = "开始日期")
    private LocalDateTime startDate;

    @Schema(description = "截止日期")
    private LocalDateTime deadline;

    @Schema(description = "执行人ID")
    private String executorId;

    @Schema(description = "项目ID")
    private String projectId;

    @Schema(description = "项目阶段ID")
    private String projectStageId;

    @Schema(description = "父任务ID")
    private String parentId;

    @Schema(description = "节点ID")
    private String nodeId;

    @Schema(description = "标签")
    private String label;

    @Schema(description = "颜色")
    private String color;

    @Schema(description = "评论类型")
    private Integer commentType;

    @Schema(description = "是否任务")
    private Integer isTask;

    @Schema(description = "评论")
    private String comment;

    @Schema(description = "状态")
    private Integer status;

    @Schema(description = "创建人")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新人")
    private String updateBy;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}