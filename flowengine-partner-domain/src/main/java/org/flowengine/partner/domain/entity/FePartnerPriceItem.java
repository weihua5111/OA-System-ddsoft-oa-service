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
 * 价盘 SKU（契约 03 卷 §3.4 / 附录 A.100.6，真源 demo/pricebook.ts PriceItem）。
 * 20261116-chenweihua：层级 标准价 ≥ 渠道价 ≥ 授权价；促销价 null＝无促销，
 * 有值时必须 ≥ 授权价且 < 渠道价。policyId 绑定返利/激励政策（授权价必须绑政策）。
 * updatedBy/updatedAt 是业务字段（映射 biz_updated_by/biz_updated_at，yyyy-MM-dd）。
 * company 档：价盘跨分公司统一，不做 owner 收敛。
 */
@Data
@Accessors(chain = true)
public class FePartnerPriceItem implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** SKU（未删除行唯一） */
    private String sku;

    private String product;

    /** 品类（缺省「未分类」，与授权产品线同词汇） */
    private String category;

    /** 标准价（目录价，层级最高） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal standardPrice;

    /** 渠道价（普通渠道提货价） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal channelPrice;

    /** 授权价（授权经销商最低价，层级最低） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal authPrice;

    /** 促销价：null＝无促销 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal promoPrice;

    /** 促销开始日 yyyy-MM-dd（可空） */
    private String promoStart;

    /** 促销结束日 yyyy-MM-dd（可空） */
    private String promoEnd;

    /** 价盘生效日 yyyy-MM-dd */
    private String effectiveFrom;

    /** 价盘失效日 yyyy-MM-dd */
    private String effectiveTo;

    /** partner_price_status 枚举：draft / active / expired */
    private String status;

    /** 绑定的返利/激励政策 id（可空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long policyId;

    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    /** 业务更新人（demo updatedBy，映射 biz_updated_by） */
    private String updatedBy;

    /** 业务更新日期 yyyy-MM-dd（demo updatedAt，映射 biz_updated_at） */
    private String updatedAt;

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