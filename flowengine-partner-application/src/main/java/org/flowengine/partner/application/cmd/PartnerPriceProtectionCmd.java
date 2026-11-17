package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 价格保护申请新增/修改入参（契约 04 卷通用资源 priceProtection / 附录 A.52，owner 档）。
 * 20261116-chenweihua：create 时 status/applyTime/applicant 由后端落（submitted/今天/登录展示名），
 * opinion 走 settle 动作；diffAmount 可空（空则按 (origPrice-newPrice)*stockQty 计）。
 * protectFrom/protectTo 为 yyyy-MM-dd 字符串（PO 层 date 列）。
 */
@Data
public class PartnerPriceProtectionCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 伙伴 id（必填） */
    private Long partnerId;

    /** 期间 yyyy-MM（必填） */
    private String period;

    /** SKU（必填） */
    private String sku;

    /** 产品名称（必填） */
    private String product;

    /** 原价（万元，缺省 0） */
    private BigDecimal origPrice;

    /** 新价（万元，缺省 0） */
    private BigDecimal newPrice;

    /** 库存数量（件，必须 > 0） */
    private Integer stockQty;

    /** 差价金额（万元，可空：空则按 (原价-新价)*库存数量 计） */
    private BigDecimal diffAmount;

    /** 保护期开始 yyyy-MM-dd（必填） */
    private String protectFrom;

    /** 保护期结束 yyyy-MM-dd（必填） */
    private String protectTo;

    /** 适用库存范围：batch/sku/channel（必填） */
    private String stockScope;

    /** 申请原因（必填） */
    private String reason;

    /** 兑付方式：deduct/cash，缺省 deduct */
    private String settleType;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}