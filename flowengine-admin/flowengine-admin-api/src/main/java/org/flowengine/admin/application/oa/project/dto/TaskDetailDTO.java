package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 任务详情DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class TaskDetailDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 任务ID */
    private String id;

    /** 任务编号 */
    private String taskNo;

    /** 任务标题 */
    private String title;

    /** 任务描述 */
    private String comment;

    /** 备注 */
    private String memo;

    /** 任务状态 */
    private Integer status;

    /** 状态名称 */
    private String statusName;

    /** 优先级 */
    private Integer priority;

    /** 紧急程度 */
    private String emergency;

    /** 紧急程度名称 */
    private String emergencyName;

    /** 任务类型 */
    private String type;

    /** 类型名称 */
    private String typeName;

    /** 工时 */
    private Integer workHour;

    /** 开始时间 */
    private String startTime;

    /** 截止时间 */
    private String deadline;

    /** 负责人ID */
    private Long executorId;

    /** 负责人名称 */
    private String executorName;

    /** 负责人头像 */
    private String executorPhoto;

    /** 操作人ID */
    private Long operatorId;

    /** 操作人名称 */
    private String operatorName;

    /** 项目ID */
    private String projectId;

    /** 项目名称 */
    private String projectName;

    /** 阶段ID */
    private String stageId;

    /** 阶段名称 */
    private String stageName;

    /** 父任务ID */
    private String parentId;

    /** 进度 */
    private Integer progress;

    /** 标签 */
    private String label;

    /** 颜色 */
    private String color;

    /** 是否完成 */
    private String readFlag;

    /** 完成时间 */
    private String finishTime;

    /** 完成人ID */
    private Long finishUserId;

    /** 完成人名称 */
    private String finishUserName;

    /** 创建者 */
    private Long createBy;

    /** 创建时间 */
    private String createTime;

    /** 更新者 */
    private Long updateBy;

    /** 更新时间 */
    private String updateTime;

    /** 子任务列表 */
    private List<TaskItemDTO> children;

    /** 附件列表 */
    private List<TaskAttachmentDTO> attachments;

    /** 评论列表 */
    private List<CommentDTO> comments;
}
