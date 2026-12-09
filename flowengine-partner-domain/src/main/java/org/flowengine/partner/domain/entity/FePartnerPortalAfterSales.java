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
 * 门户售后单（表 fe_partner_portal_after_sales，迁移 V20261209_01）。
 * 真源 oa-web src/views/partner/demo/portal-aftersales.ts 的 AfterSalesCase。
 *
 * <p>纯 POJO；对外字段：id/asNo/partnerId/orderId/orderNo/sku/product/type/qty/amount/reason/
 * status/createdAt/handledAt/reply。
 * amount 是「元」BigDecimal（与门户订单 price「元/件」同口径，非万元）：退货/换货 = qty × 订单单价，
 * 索赔取伙伴申报金额；前端演示层按万元展示时自行 / 10000。
 * 各 *_at 日期粒度 yyyy-MM-dd，String 承接，PO date 列。
 *
 * <p>退货 / 换货 / 索赔统一落一张表：采购侧 fe_partner_return_order 是「采购方对供应商」语义，
 * 且 type 是自由 varchar 无枚举约束，语义与门户自助不符，故不复用。
 */
@Data
@Accessors(chain = true)
public class FePartnerPortalAfterSales implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 售后单号 AS-{年}-{雪花 id} */
    private String asNo;

    /** 伙伴主档 id（门户身份裁剪） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 门户订单 id（仅 shipped / received 可申请） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderId;

    /** 门户订单号（冗余自订单，便于列表展示） */
    private String orderNo;

    /** 目录 SKU（冗余自订单） */
    private String sku;

    /** 产品名称（冗余自订单） */
    private String product;

    /** after_sales_type：return 退货 / exchange 换货 / claim 索赔 */
    private String type;

    /** 涉及数量（退货 / 换货须 > 0 且不超过订单数量；索赔固定取订单数量） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer qty;

    /** 涉及金额（元，非万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal amount;

    /** 售后原因（申请必填，可追溯） */
    private String reason;

    /** after_sales_status：submitted / approved / rejected / done / cancelled */
    private String status;

    /** 申请日期 yyyy-MM-dd */
    private String createdAt;

    /** 处理日期 yyyy-MM-dd（撤销 / 平台处理时落） */
    private String handledAt;

    /** 平台处理回复（平台处理必填） */
    private String reply;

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
