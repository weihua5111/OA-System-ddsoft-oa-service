package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 首页任务DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "首页任务DTO")
public class TaskDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "任务ID")
    private String id;

    @Schema(description = "任务标题")
    private String title;

    @Schema(description = "任务描述")
    private String description;

    @Schema(description = "所属项目ID")
    private String projectId;

    @Schema(description = "所属项目名称")
    private String projectName;

    @Schema(description = "任务状态: todo-待办, in_progress-进行中, done-已完成, closed-已关闭")
    private String status;

    @Schema(description = "状态名称")
    private String statusName;

    @Schema(description = "优先级: 1-低, 2-中, 3-高, 4-紧急")
    private Integer priority;

    @Schema(description = "优先级名称")
    private String priorityName;

    @Schema(description = "负责人ID")
    private Long assigneeId;

    @Schema(description = "负责人名称")
    private String assigneeName;

    @Schema(description = "负责人头像")
    private String assigneeAvatar;

    @Schema(description = "创建人ID")
    private Long createBy;

    @Schema(description = "创建人名称")
    private String createByName;

    @Schema(description = "开始日期")
    private String startDate;

    @Schema(description = "截止日期")
    private String dueDate;

    @Schema(description = "预估工时(小时)")
    private Double estimatedHours;

    @Schema(description = "实际工时(小时)")
    private Double actualHours;

    @Schema(description = "完成进度(%)")
    private Integer progress;

    @Schema(description = "标签列表")
    private List<String> tags;

    @Schema(description = "子任务数量")
    private Integer subtaskCount;

    @Schema(description = "已完成子任务数量")
    private Integer completedSubtaskCount;

    @Schema(description = "附件数量")
    private Integer attachmentCount;

    @Schema(description = "评论数量")
    private Integer commentCount;

    @Schema(description = "是否逾期: 0-否, 1-是")
    private String isOverdue;

    @Schema(description = "创建时间")
    private String createTime;

    @Schema(description = "更新时间")
    private String updateTime;
}
