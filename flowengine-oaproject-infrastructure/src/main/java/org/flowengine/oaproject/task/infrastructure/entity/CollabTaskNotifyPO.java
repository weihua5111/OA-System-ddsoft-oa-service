package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskNotify;

/**
 * 通知记录持久化实体（collab_task_notify，B-P3-02）
 *
 */
@Data
@TableName("collab_task_notify")
public class CollabTaskNotifyPO implements CollabTaskNotify, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 接收人 */
    private Long userId;

    /** 关联任务 */
    private Long taskId;

    /** 渠道 system/im/email/sms */
    private String channel;

    /** 标题 */
    private String title;

    /** 内容 */
    private String content;

    /** 级别 1普通/2强 */
    private Integer level;

    /** 业务类型 assign/report/acceptance/risk... */
    private String bizType;

    /** 业务ID */
    private Long bizId;

    /** 合并分组键 */
    private String mergeKey;

    /** 0未读/1已读 */
    private Integer readFlag;

    /** 阅读时间 */
    private LocalDateTime readTime;

    private LocalDateTime createTime;

    @TableLogic
    private Integer delFlag;
}