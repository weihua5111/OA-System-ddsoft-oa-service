package org.flowengine.monitor.domain.model.aggregate;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

/**
 * 监控告警历史记录实体
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("monitor_alert_history")
public class MonitorAlertHistory implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 历史ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 告警规则ID
     */
    private Long alertId;

    /**
     * 告警规则名称
     */
    private String alertName;

    /**
     * 告警类型
     */
    private String alertType;

    /**
     * 告警级别
     */
    private Integer alertLevel;

    /**
     * 告警消息
     */
    private String message;

    /**
     * 当前指标值
     */
    private BigDecimal metricValue;

    /**
     * 阈值
     */
    private BigDecimal threshold;

    /**
     * 告警状态（0_触发中 1_已通知 2_已确认 3_已解决 4_已忽略）
     */
    private Integer status;

    /**
     * 触发时间
     */
    @TableField(fill = FieldFill.INSERT)
    private Date triggerTime;

    /**
     * 通知时间
     */
    private Date notifyTime;

    /**
     * 确认时间
     */
    private Date confirmTime;

    /**
     * 确认用户ID
     */
    private Long confirmUserId;

    /**
     * 解决时间
     */
    private Date resolveTime;

    /**
     * 忽略时间
     */
    private Date ignoreTime;

    /**
     * 忽略用户ID
     */
    private Long ignoreUserId;

    /**
     * 忽略原因
     */
    private String ignoreReason;

    /**
     * 解决备注
     */
    private String resolveRemark;

    /**
     * 租户编号
     */
    private String tenantId;
}
