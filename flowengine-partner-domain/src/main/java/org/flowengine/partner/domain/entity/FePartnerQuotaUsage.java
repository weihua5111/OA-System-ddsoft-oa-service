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
 * 配额占用/释放流水（契约 04 卷专项 X2，真源 demo/quota.ts QuotaUsage）。
 * 20261116-chenweihua：随配额公司档；同 quotaId+orderNo 的 occupy 流水部分唯一（幂等闸）。
 */
@Data
@Accessors(chain = true)
public class FePartnerQuotaUsage implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long quotaId;

    /** partner_quota_usage_type：occupy / release */
    private String type;

    /** 金额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal amount;

    /** 关联提货单号 */
    private String orderNo;

    /** 释放原因（occupy 可空） */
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
