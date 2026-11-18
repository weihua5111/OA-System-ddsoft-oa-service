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
 * 伙伴采购贡献快照（契约 05 卷 §5.10 专项族 analytics，表 fe_partner_contribution，迁移 55）。
 * 20261116-chenweihua：360 分析的独立贡献口径（不与订单/结算域实时汇总打架）。种子 24 条 p001–p024（partner_id 9001–9024）。
 *
 * <p>纯 POJO；只存原始贡献字段（partnerId/amount/grossProfit/lastOrderDays/orders）。
 * 附录 A.100.24 的 PartnerAnalytics 是派生投影视图（见 application.dto.PartnerAnalyticsDTO），
 * recency/frequency/monetary/segment/strength/risk 等全部由服务层跨域合成，不落库。
 * 附录未列 id、version ⇒ partner_id 即主键（非雪花）、无 version。金额万元 BigDecimal；grossProfit 可负。
 */
@Data
@Accessors(chain = true)
public class FePartnerContribution implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 伙伴 id（主键，字符串出参） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 累计贡献额/采购额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal amount;

    /** 毛利额（万元，可负） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal grossProfit;

    /** 最近一次采购距今天数 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer lastOrderDays;

    /** 累计采购频次 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer orders;

    @JsonIgnore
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