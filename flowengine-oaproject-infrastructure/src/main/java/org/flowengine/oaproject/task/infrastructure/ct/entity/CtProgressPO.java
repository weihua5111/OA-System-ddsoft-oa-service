package org.flowengine.oaproject.task.infrastructure.ct.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * ct_progress 持久化实体（ct 重构 T0-02，字段与 V20261116_32/33 逐列一致）
 */
@Data
@TableName(value = "ct_progress")
public class CtProgressPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 任务ID */
    private Long taskId;

    /** 作者ID */
    private Long authorId;

    /** 标题 */
    private String title;

    /** 内容 */
    private String content;

    /** 健康度 GREEN/YELLOW/RED */
    private String health;

    /** 进展时进度快照 */
    private Integer progressValue;

    /** 工作日期 */
    private LocalDate workDate;

    /** 汇报类别 */
    private String reportKind;

    /** 评价状态 */
    private Integer reviewStatus;

    /** 评价人ID */
    private Long reviewerId;

    /** 评价意见 */
    private String reviewComment;

    /** 评价时间 */
    private LocalDateTime reviewTime;

    /** 创建人 */
    private Long createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 */
    private Long updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 逻辑删除 0存在/1删除 */
    @TableLogic
    private Integer delFlag;

    /** 租户ID */
    private String tenantId;
}
