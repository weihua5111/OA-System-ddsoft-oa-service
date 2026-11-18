package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 配额变更日志（契约 04 卷专项 X2，真源 demo/quota.ts QuotaChangeLog）。
 * 20261116-chenweihua：随配额公司档；adjust/freeze/unfreeze 动作追加，只插不改。
 */
@Data
@Accessors(chain = true)
public class FePartnerQuotaChangeLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long quotaId;

    /** adjust / freeze / unfreeze */
    private String changeType;

    /** 变更前上限（万元，freeze/unfreeze 可空） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal fromLimit;

    /** 变更后上限（万元，freeze/unfreeze 可空） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal toLimit;

    private String reason;

    /** 操作人（PartnerAudit.nickName()） */
    private String operator;

    /** 发生日期 yyyy-MM-dd */
    private String occurAt;

    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    @JsonIgnore
    private String delFlag;

    @JsonIgnore
    private String tenantId;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}
