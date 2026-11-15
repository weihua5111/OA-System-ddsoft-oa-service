package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 询价单新增/修改入参（契约 02 卷 §2.2，附录 A.100.1）。
 *
 * <p>20261115-chenweihua：兼容两种形状 —— 契约 {@code items:[{sku,name,qty,targetPrice}]} 数组，
 * 与前端 demo createRfq 的单条 {@code qty/targetPrice}（未传 items 时按单条建一个明细）。
 * rfqNo/status/invitedCount/estAmount/createdAt 为系统维护字段，不接受客户端入参。
 * suppliers 非空时创建即邀请（invitedCount + 状态 quoting），否则草稿。
 */
@Data
public class PartnerRfqCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String title;
    private String category;
    /** 报价截止日期 yyyy-MM-dd */
    private String deadline;
    /** single/dual/multi */
    private String strategy;
    private String remark;
    /** 采购员（缺省取当前登录人展示名） */
    private String buyer;

    /** 询价明细（契约形状，优先） */
    private List<Item> items;
    /** 单条需求量（demo 形状，items 为空时用） */
    private BigDecimal qty;
    /** 单条目标单价 元/件（demo 形状，items 为空时用） */
    private BigDecimal targetPrice;

    /** 创建即邀请的供应商 id 列表（可选） */
    private List<Long> suppliers;

    /** 归属（可选覆盖，缺省当前登录人/部门） */
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;

    /** 乐观锁版本号：修改必带 */
    private Integer version;

    /** 询价明细行 */
    @Data
    public static class Item implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String id;
        /** 物料名（契约 name / demo product 二者皆可） */
        private String product;
        private String name;
        private String sku;
        private BigDecimal qty;
        private String unit;
        /** 目标单价 元/件 */
        private BigDecimal targetPrice;
    }
}