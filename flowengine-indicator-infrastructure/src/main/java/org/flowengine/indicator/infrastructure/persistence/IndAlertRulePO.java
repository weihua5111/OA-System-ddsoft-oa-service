package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 预警规则持久化对象（ind_alert_rule）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_alert_rule")
public class IndAlertRulePO {

    @TableId(type = IdType.INPUT)
    private String id;

    private String indicatorId;

    private String indicatorName;

    private String caliber;

    private String scene;

    private String level;

    private String cycle;

    private String effective;

    private String valid;

    private Integer templateId;

    private String templateName;

    /** char(1) '0'/'1' */
    private String enabled;

    private String monitorItem;

    /** 四档阈值 JSON 文本 */
    private String thresholdsJson;

    private Integer levels;

    private String grouping;

    private String silence;

    private String inhibit;

    private Integer pending;

    private String escalation;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
