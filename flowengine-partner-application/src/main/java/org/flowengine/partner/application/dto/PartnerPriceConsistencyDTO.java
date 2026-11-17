package org.flowengine.partner.application.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 价盘一致性结论行（契约 03 卷 §3.4 GET /partner/pricebook/consistency）。
 * 20261116-chenweihua：只输出有异常的 SKU（demo consistencyIssues 过滤 issues.length>0）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PartnerPriceConsistencyDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** SKU */
    private String sku;

    /** 一致性异常描述列表（9 判定） */
    private List<String> issues;
}
