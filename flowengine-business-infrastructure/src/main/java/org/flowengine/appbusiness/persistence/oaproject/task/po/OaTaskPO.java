package org.flowengine.appbusiness.persistence.oaproject.task.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * OA任务持久化实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("oa_task")
public class OaTaskPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private Long createBy;
    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateBy;
    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 任务ID (BIGSERIAL -> Long) */
    private Long id;

    /** 任务流水号 */
    private String taskNo;

    /** 任务标题 */
    private String title;

    /** 任务描述 */
    private String comment;

    /** 备注 */
    private String memo;

    /** 状态: 0全部 1待分配 2未开启 3进行中 4已超时 5已完成 9已归档 */
    private Integer status;

    /** 优先级 1-5 */
    private Integer priority;

    /** 紧急程度: normal/urgent/critical */
    private String emergenry;

    /** 任务类型: normal/urgent/project */
    private String type;

    /** 工时(小时) */
    private Integer workHour;

    /** 开始时间 */
    private LocalDateTime startDate;

    /** 截止时间 */
    private LocalDateTime deadline;

    /** 标题颜色 */
    private String color;

    /** 标签(多个用逗号分隔) */
    private String label;

    /** 是否开启评论: 0否 1是 */
    private Integer commentType;

    /** 是否周期任务: 0否 1是 */
    private Integer isTask;

    /** 阅读标志: 0未读 1已读 */
    private String readFlag;

    /** 负责人ID */
    private Long executorId;

    /** 负责人名称 */
    private String executorName;

    /** 负责人头像 */
    private String executorPhoto;

    /** 完成操作人ID */
    private Long operatorId;

    /** 完成操作人名称 */
    private String operatorName;

    /** 父任务ID */
    private Long parentId;

    /** 关联项目ID */
    private Long projectId;

    /** 关联项目名称 */
    private String projectName;

    /** 关联阶段ID */
    private Long projectStageId;

    /** 关联阶段名称 */
    private String projectStageName;

    /** 关联节点ID */
    private Long nodeId;

    /** 关联节点名称 */
    private String nodeName;

    /** 内容URL */
    private String contentUrl;

    /** APP内容URL */
    private String appContentUrl;

    /** 完成时间 */
    private LocalDateTime finishDate;

    /** 完成人ID */
    private Long finishUserId;

    /** 完成人名称 */
    private String finishUserName;

    /** 进度(0-100) */
    private Integer progress;

    /** 租户ID */
    private Long tenantId;

    /** 备注 */
    private String remark;

    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}
