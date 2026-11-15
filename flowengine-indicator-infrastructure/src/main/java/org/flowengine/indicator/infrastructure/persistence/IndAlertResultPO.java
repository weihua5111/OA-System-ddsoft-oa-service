package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 告警结果持久化对象（ind_alert_result）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_alert_result")
public class IndAlertResultPO {

    @TableId(type = IdType.INPUT)
    private String id;

    private String indicatorId;

    private String indicatorName;

    private String unitId;

    private String unitName;

    private String cycle;

    private BigDecimal value;

    private BigDecimal target;

    private BigDecimal dev;

    private String level;

    private Integer streak;

    private String ruleId;

    /** SQL 敏感词已换名（契约字段是 precision） */
    private BigDecimal precisionVal;

    private Integer dir;

    private String groupId;

    private String silenced;

    private String inhibited;

    private String firstSeen;

    private String runbook;

    private String delFlag;

    private String tenantId;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
