package org.flowengine.monitor.domain.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

/**
 * 监控告警规则视图对象
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Schema(description = "监控告警规则视图对象")
public class MonitorAlertVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "告警ID")
    private Long id;

    @Schema(description = "告警名称")
    private String alertName;

    @Schema(description = "告警类型")
    private String alertType;

    @Schema(description = "告警类型名称")
    private String alertTypeName;

    @Schema(description = "告警级别，1_info 2_warning 3_error 4_critical")
    private Integer alertLevel;

    @Schema(description = "告警级别名称")
    private String alertLevelName;

    @Schema(description = "监控指标")
    private String metric;

    @Schema(description = "条件运算符")
    private String operator;

    @Schema(description = "阈值")
    private BigDecimal threshold;

    @Schema(description = "持续时间（秒）")
    private Integer duration;

    @Schema(description = "告警间隔（秒）")
    private Integer interval;

    @Schema(description = "告警消息模板")
    private String messageTemplate;

    @Schema(description = "通知方式")
    private String notifyWays;

    @Schema(description = "通知用户ID列表")
    private String notifyUserIds;

    @Schema(description = "禁用状态（0禁用 1启用）")
    private Integer status;

    @Schema(description = "禁用状态名称")
    private String statusName;

    @Schema(description = "告警次数")
    private Integer alertCount;

    @Schema(description = "最后告警时间")
    private Date lastAlertTime;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创建时间")
    private Date createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "更新时间")
    private Date updateTime;

    @Schema(description = "备注")
    private String remark;
}
