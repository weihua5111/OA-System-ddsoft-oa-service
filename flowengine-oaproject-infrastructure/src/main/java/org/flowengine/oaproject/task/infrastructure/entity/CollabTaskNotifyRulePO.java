package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskNotifyRule;

/**
 * 通知规则持久化实体（collab_task_notify_rule，B-P3-02：免打扰/提前N/合并）
 *
 */
@Data
@TableName("collab_task_notify_rule")
public class CollabTaskNotifyRulePO implements CollabTaskNotifyRule, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 渠道 */
    private String channel;

    /** 免打扰窗口起 */
    private LocalTime dndStart;

    /** 免打扰窗口止 */
    private LocalTime dndEnd;

    /** 提前N天提醒 */
    private Integer advanceDays;

    /** 是否合并推送 1合并/0逐条 */
    private Integer mergeFlag;

    /** 1启用/0停用 */
    private Integer enabled;

    private Long createBy;

    private LocalDateTime createTime;
}