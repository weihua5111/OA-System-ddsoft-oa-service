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
 * 门户询价（契约 05 卷 §5.6 专项族 portal，表 fe_partner_portal_inquiry）。
 * 20261116-chenweihua：伙伴自助交易数据（partnerId 归属，列表按门户身份裁剪），不补业务种子。
 *
 * <p>纯 POJO；对外字段以附录 A.100.14 为准
 * （id/inqNo/partnerId/sku/product/qty/targetPrice/note/status/createdAt/quotedPrice/quotedAt/quoteValidTo/quoteNote）。
 * targetPrice/quotedPrice 是「元/件」BigDecimal（非万元）；createdAt/quotedAt/quoteValidTo 日期粒度 yyyy-MM-dd，String 承接，PO date 列。
 *
 * <p>提交（submitted）→ 平台报价（quoted）→ 接受报价闭环（closed，跨资源生成订单）；
 * 报价过期（quoteValidTo &lt; 今日）不可接受。目录与目标价校验在应用层逐字搬 demo checkInquiry。
 */
@Data
@Accessors(chain = true)
public class FePartnerPortalInquiry implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 询价单号 INQ-{年}-{雪花 id} */
    private String inqNo;

    /** 伙伴主档 id（门户身份裁剪） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 目录 SKU（须价盘 status=active） */
    private String sku;

    /** 产品名称（冗余自价盘） */
    private String product;

    /** 询价数量（须 > 0） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer qty;

    /** 目标价（元/件，须 > 0） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal targetPrice;

    /** 询价备注 */
    private String note;

    /** inquiry_status：submitted/quoted/closed/expired */
    private String status;

    /** 询价日期 yyyy-MM-dd */
    private String createdAt;

    /** 平台报价（元/件，可空） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal quotedPrice;

    /** 报价日期 yyyy-MM-dd */
    private String quotedAt;

    /** 报价有效期 yyyy-MM-dd（过期不可接受） */
    private String quoteValidTo;

    /** 报价说明 */
    private String quoteNote;

    /** 乐观锁版本号 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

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