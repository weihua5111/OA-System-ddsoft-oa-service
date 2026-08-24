package org.flowengine.monitor.domain.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

/**
 * 监控告警历史视图对象
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Schema(description = "监控告警历史视图对象")
public class MonitorAlertHistoryVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "历史ID")
    private Long id;

    @Schema(description = "告警规则ID")
    private Long alertId;

    @Schema(description = "告警规则名称")
    private String alertName;

    @Schema(description = "告警类型")
    private String alertType;

    @Schema(description = "告警类型名称")
    private String alertTypeName;

    @Schema(description = "告警级别")
    private Integer alertLevel;

    @Schema(description = "告警级别名称")
    private String alertLevelName;

    @Schema(description = "告警消息")
    private String message;

    @Schema(description = "当前指标值")
    private BigDecimal metricValue;

    @Schema(description = "阈值")
    private BigDecimal threshold;

    @Schema(description = "告警状态（0_触发中 1_已通知 2_已确认 3_已解决 4_已忽略）")
    private Integer status;

    @Schema(description = "告警状态名称")
    private String statusName;

    @Schema(description = "触发时间")
    private Date triggerTime;

    @Schema(description = "通知时间")
    private Date notifyTime;

    @Schema(description = "确认时间")
    private Date confirmTime;

    @Schema(description = "确认用户ID")
    private Long confirmUserId;

    @Schema(description = "确认用户名")
    private String confirmUserName;

    @Schema(description = "解决时间")
    private Date resolveTime;

    @Schema(description = "忽略时间")
    private Date ignoreTime;

    @Schema(description = "忽略用户ID")
    private Long ignoreUserId;

    @Schema(description = "忽略用户名")
    private String ignoreUserName;

    @Schema(description = "忽略原因")
    private String ignoreReason;

    @Schema(description = "解决备注")
    private String resolveRemark;
}
