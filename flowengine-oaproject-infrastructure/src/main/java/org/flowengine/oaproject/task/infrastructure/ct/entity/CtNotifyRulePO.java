package org.flowengine.oaproject.task.infrastructure.ct.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.LocalTime;
import lombok.Data;

/**
 * ct_notify_rule 持久化实体（ct 重构 T0-02，字段与 V20261116_32/33 逐列一致）
 */
@Data
@TableName(value = "ct_notify_rule")
public class CtNotifyRulePO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 提前提醒天数 */
    private Integer advanceDays;

    /** 免打扰开始 */
    private LocalTime dndStart;

    /** 免打扰结束 */
    private LocalTime dndEnd;

    /** 是否合并 */
    private Integer mergeFlag;

    /** 订阅渠道 */
    private String channels;

    /** 是否启用 */
    private Integer enabled;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 租户ID */
    private String tenantId;
}
