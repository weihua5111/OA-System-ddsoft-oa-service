package org.flowengine.asset.domain.service;

import org.flowengine.common.core.exception.ServiceException;

import java.math.BigDecimal;

/**
 * 采购入库规则。为什么把过账单独校验：库存增加只有这一个入口，
 * 草稿可以反复保存，过账必须一次性且只允许 DRAFT→POSTED。
 */
public final class StockInPolicy {

    public static final String DRAFT = "DRAFT";
    public static final String POSTED = "POSTED";
    public static final String PURCHASE_IN = "PURCHASE_IN";

    private StockInPolicy() {
    }

    public static void assertPostable(String status) {
        if (!DRAFT.equals(status)) {
            throw new ServiceException("[ASSET_006] 只有草稿入库单可以过账；重复过账已被拒绝");
        }
    }

    public static int assertQuantity(Integer quantity) {
        if (quantity == null || quantity <= 0) {
            throw new ServiceException("[ASSET_006] 入库数量必须为正数");
        }
        return quantity;
    }

    /** 金额在领域层用 BigDecimal 计算，禁止 float/double 造成精度漂移 */
    public static BigDecimal amount(Integer quantity, BigDecimal unitPrice) {
        BigDecimal price = unitPrice == null ? BigDecimal.ZERO : unitPrice;
        return price.multiply(BigDecimal.valueOf(quantity));
    }
}
