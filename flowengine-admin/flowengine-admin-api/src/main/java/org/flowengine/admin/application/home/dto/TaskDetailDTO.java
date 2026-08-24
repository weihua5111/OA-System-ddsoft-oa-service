package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 首页任务详情DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "首页任务详情DTO")
public class TaskDetailDTO implements Serializable {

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

    @Schema(description = "所属阶段ID")
    private String stageId;

    @Schema(description = "所属阶段名称")
    private String stageName;

    @Schema(description = "任务状态")
    private String status;

    @Schema(description = "状态名称")
    private String statusName;

    @Schema(description = "优先级")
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

    @Schema(description = "附件列表")
    private List<TaskAttachmentDTO> attachments;

    @Schema(description = "子任务列表")
    private List<TaskDTO> subtasks;

    @Schema(description = "评论列表")
    private List<TaskCommentDTO> comments;

    @Schema(description = "活动日志")
    private List<TaskActivityDTO> activities;

    @Schema(description = "是否逾期")
    private String isOverdue;

    @Schema(description = "创建时间")
    private String createTime;

    @Schema(description = "更新时间")
    private String updateTime;

    @Data
    @Schema(description = "任务附件")
    public static class TaskAttachmentDTO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String id;
        private String fileName;
        private String fileUrl;
        private Long fileSize;
        private String uploadBy;
        private String uploadTime;
    }

    @Data
    @Schema(description = "任务评论")
    public static class TaskCommentDTO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String id;
        private String content;
        private Long userId;
        private String userName;
        private String userAvatar;
        private String createTime;
    }

    @Data
    @Schema(description = "任务活动")
    public static class TaskActivityDTO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String id;
        private String action;
        private String detail;
        private Long userId;
        private String userName;
        private String createTime;
    }
}
