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
 * 返利结算单（契约 04 卷通用资源 rebateSettlement / 附录 A.38，真源 demo/business.ts RebateSettlement）。
 * 20261116-chenweihua：owner 档独立归属；rate 存 0–1；金额万元。
 */
@Data
@Accessors(chain = true)
public class FePartnerRebateSettlement implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String dealer;

    /** 政策名称（自由文本，A.38 policy:string；非政策 id 引用） */
    private String policy;

    private String period;

    /** 结算基数（万元，A.38 base） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal base;

    /** 返利率（0–1） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal rate;

    /** 返利金额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal amount;

    /** partner_rebate_settlement_status：calc / confirmed / paid */
    private String status;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    private String ownerName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    private String deptName;

    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    private String remark;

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
