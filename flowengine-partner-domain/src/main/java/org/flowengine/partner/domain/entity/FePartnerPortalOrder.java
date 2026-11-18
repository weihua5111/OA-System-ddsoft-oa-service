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
 * 伙伴订单（契约 05 卷 §5.6 专项族 portal，表 fe_partner_portal_order）。
 * 20261116-chenweihua：伙伴自助交易数据（partnerId 归属，列表按门户身份裁剪），不补业务种子。
 *
 * <p>纯 POJO；对外字段以附录 A.100.14 为准
 * （id/orderNo/partnerId/sku/product/qty/price/status/createdAt/submittedAt/confirmedAt/shippedAt/receivedAt/cancelledAt/cancelReason/trackingNo/inquiryId/note）。
 * price 是「元/件」BigDecimal（非万元）；订单金额（万元）= qty×price/10000 仅前端派生展示，不落库。
 * 各 *_at 日期粒度 yyyy-MM-dd，String 承接，PO date 列。
 *
 * <p>草稿（draft，提货价 portalPriceOf）→ 提交（submitted）→ 平台确认（confirmed）→ 发货（shipped）→ 收货（received）；
 * 取消（cancelled，原因必填）。confirmed/shipped 由平台侧落，门户自助只做 submit/cancel/confirm-receive。
 * 接受报价生成的订单直接 submitted（price=quotedPrice、inquiryId 回填）。
 */
@Data
@Accessors(chain = true)
public class FePartnerPortalOrder implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 订单号 PO-{年}-{雪花 id} */
    private String orderNo;

    /** 伙伴主档 id（门户身份裁剪） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 目录 SKU（须价盘 status=active） */
    private String sku;

    /** 产品名称（冗余自价盘） */
    private String product;

    /** 下单数量（须 > 0） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer qty;

    /** 成交单价（元/件） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal price;

    /** portal_order_status：draft/submitted/confirmed/shipped/received/cancelled */
    private String status;

    /** 创建日期 yyyy-MM-dd */
    private String createdAt;

    /** 提交日期 yyyy-MM-dd（确认超时判定起点，超 7 天未确认即超时） */
    private String submittedAt;

    /** 平台确认日期 yyyy-MM-dd */
    private String confirmedAt;

    /** 发货日期 yyyy-MM-dd */
    private String shippedAt;

    /** 确认收货日期 yyyy-MM-dd */
    private String receivedAt;

    /** 取消日期 yyyy-MM-dd */
    private String cancelledAt;

    /** 取消原因（撤单必填，可追溯） */
    private String cancelReason;

    /** 物流单号（平台发货侧落） */
    private String trackingNo;

    /** 来源询价 id（接受报价生成订单时回填，可空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long inquiryId;

    /** 订单备注 */
    private String note;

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