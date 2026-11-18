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
 * 激励政策（契约 04 卷通用资源 incentivePolicy / 附录 A.49，真源 demo/incentive.ts IncentivePolicy）。
 * 20261116-chenweihua：公司档（无归属收敛）。desc 映射 policy_desc 列（避开 SQL 保留字）。
 * 分卷正文 tiers/validFrom/validTo/scope 为字段漂移，以附录 A + demo 形状为准。
 */
@Data
@Accessors(chain = true)
public class FePartnerIncentivePolicy implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** partner_incentive_type：rebate / mdf / spif / ship_debit / price_protection */
    private String type;

    private String name;

    /** all 或伙伴分层 code（如 gold） */
    private String partnerScope;

    /** partner_incentive_base：sell_in / sell_out */
    private String baseType;

    /** partner_incentive_calc：achievement / tier / qty / amount */
    private String calcType;

    /** 达成阈值 / 分层阈值 / 数量单价基准（万元或件，按 calcType 语义） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal threshold;

    /** 计提比率（0–1） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal rate;

    /** 分层加成比率（0–1） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal tierBonusRate;

    /** 享受加成的分层 code，逗号分隔 */
    private String bonusTierScope;

    /** 政策期间 yyyy-MM */
    private String period;

    /** partner_incentive_policy_status：draft / active / paused / expired */
    private String status;

    /** 预算（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal budget;

    /** 政策说明（映射 policy_desc） */
    private String desc;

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
