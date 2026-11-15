package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 采购订单建单入参（契约 02 卷 §2.3，附录 A.100.3）。
 *
 * <p>20261115-chenweihua：兼容两种形状 —— 契约 {@code items:[{sku,name,qty,price}]} 数组 + promiseDate，
 * 与前端 demo createOrder 的单条 {@code product/sku/qty/unitPrice/promisedDate}（未传 items 时按单条建一行）。
 * poNo/status/orderDate/totalAmount/deliveryAddress/changeCount 为系统维护字段，不接受客户端入参。
 */
@Data
public class PartnerOrderCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;
    /** 乐观锁版本号（修改必带） */
    private Integer version;

    /** 供应商伙伴 id（必选） */
    private Long partnerId;
    /** 关联寻源单 id（可选，直接下单留空） */
    private Long rfqId;
    private String remark;
    /** 采购员（缺省「采购部·周敏」，与 demo 兜底一致） */
    private String buyer;

    /** 订单行（契约形状，优先） */
    private List<Item> items;
    /** 承诺交期 yyyy-MM-dd（契约 promiseDate / demo promisedDate 二者皆可） */
    private String promiseDate;
    private String promisedDate;

    /** 单条物料名（demo 形状，items 为空时用） */
    private String product;
    private String sku;
    private BigDecimal qty;
    private BigDecimal unitPrice;

    /** 归属（可选覆盖，缺省当前登录人/部门） */
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;

    /** 订单行 */
    @Data
    public static class Item implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        /** 物料名（契约 name / demo product 二者皆可） */
        private String product;
        private String name;
        private String sku;
        private BigDecimal qty;
        /** 单价 元/件（demo unitPrice / 契约 price 二者皆可） */
        private BigDecimal unitPrice;
        private BigDecimal price;
    }
}
