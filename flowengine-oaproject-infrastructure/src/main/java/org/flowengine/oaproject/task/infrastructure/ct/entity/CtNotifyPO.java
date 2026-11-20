package org.flowengine.oaproject.task.infrastructure.ct.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * ct_notify 持久化实体（ct 重构 T0-02，字段与 V20261116_32/33 逐列一致）
 */
@Data
@TableName(value = "ct_notify")
public class CtNotifyPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 通知渠道 system/im/email */
    private String channel;

    /** 层级（1基，根=1） */
    private Integer level;

    /** 挂载业务类型 task/progress/comment */
    private String bizType;

    /** 挂载业务ID */
    private Long bizId;

    /** 标题 */
    private String title;

    /** 内容 */
    private String content;

    /** 合并键 */
    private String mergeKey;

    /** 已读标志 */
    private Integer readFlag;

    /** 阅读时间 */
    private LocalDateTime readTime;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 租户ID */
    private String tenantId;
}
