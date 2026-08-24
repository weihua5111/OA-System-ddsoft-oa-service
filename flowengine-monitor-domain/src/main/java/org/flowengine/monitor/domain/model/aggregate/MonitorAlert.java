package org.flowengine.monitor.domain.model.aggregate;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

/**
 * 监控告警规则实体
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("monitor_alert")
public class MonitorAlert implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 告警ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 告警名称
     */
    private String alertName;

    /**
     * 告警类型（cpu memory disk network jvm database application custom）
     */
    private String alertType;

    /**
     * 告警级别（1_info 2_warning 3_error 4_critical）
     */
    private Integer alertLevel;

    /**
     * 监控指标
     */
    private String metric;

    /**
     * 条件运算符（gt gte lt lte eq neq）
     */
    private String operator;

    /**
     * 阈值
     */
    private BigDecimal threshold;

    /**
     * 持续时间（秒）
     */
    private Integer duration;

    /**
     * 告警间隔（秒）
     */
    private Integer interval;

    /**
     * 告警消息模板
     */
    private String messageTemplate;

    /**
     * 通知方式（1_邮件 2_短信 3_微信 4_钉钉 5_Webhook）
     */
    private String notifyWays;

    /**
     * 通知用户ID列表
     */
    private String notifyUserIds;

    /**
     * 启用状态（0禁用 1启用）
     */
    private Integer status;

    /**
     * 告警次数
     */
    private Integer alertCount;

    /**
     * 最后告警时间
     */
    private Date lastAlertTime;

    /**
     * 创建者
     */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private Date createTime;

    /**
     * 更新者
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date updateTime;

    /**
     * 备注
     */
    private String remark;

    /**
     * 租户编号
     */
    private String tenantId;
}
