package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 驾驶舱供应商指标（契约 06 卷 §6.7，附录 A SupplierMetric）。
 * 20261117-chenweihua：top5 name 返回供应商名称（非 id）；newApproved 取 identity 族注册通过数；
 * top5Share = TOP5 成交额 ÷ 成交总额（4 位）。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class SupplierMetric {

    private Integer total = 0;
    private Integer blacklisted = 0;
    private Integer newApproved = 0;
    private BigDecimal top5Share = BigDecimal.ZERO;
    private List<Top5> top5 = new ArrayList<>();

    /** TOP5 供应商成交额（名称 + 金额万元 2 位） */
    @Data
    @Accessors(chain = true)
    public static class Top5 {

        private String name;
        private BigDecimal amount = BigDecimal.ZERO;
    }
}