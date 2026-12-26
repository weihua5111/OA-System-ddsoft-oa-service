package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 控制库主实体。关键控制（isKey=1）不可删除，只能置 INVALID。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class Control extends AuditEntity {

    private String orgName;

    private String code;

    private String name;

    private String objective;

    private String description;

    /** PREVENT 预防 / DETECT 发现 / CORRECT 纠正 */
    private String controlType;

    /** MANUAL 人工 / AUTO 自动 / HYBRID 混合 */
    private String controlMode;

    /** EACH 每笔 / DAILY / WEEKLY / MONTHLY / QUARTERLY / YEARLY / ADHOC 不定期 */
    private String frequency;

    private String ownerId;

    private String ownerName;

    /** 自动/混合控制的承载系统；controlMode=AUTO 时必填 */
    private String systemName;

    private Integer isKey;

    private String designEffectiveness;

    private String operatingEffectiveness;

    private String status;

    private LocalDateTime lastTestAt;

    private LocalDate nextTestAt;

    private String remark;
}