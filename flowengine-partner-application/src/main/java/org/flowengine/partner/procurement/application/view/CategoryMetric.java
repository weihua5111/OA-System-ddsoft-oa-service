package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 驾驶舱五分类交易额（契约 06 卷 §6.7，附录 A CategoryMetric）。
 * 20261117-chenweihua：count 该分类项目数；amount 该分类项目关联中标金额合计（万元 2 位）。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class CategoryMetric {

    private String key;
    private String name;
    private Integer count = 0;
    private BigDecimal amount = BigDecimal.ZERO;
}