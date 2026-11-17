package org.flowengine.partner.procurement.domain.model;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 定标异议（附录 Award.objections 元素）。
 * 20261117-chenweihua：at(yyyy-MM-dd)/reason/result?（处理结论）。
 */
@Data
@Accessors(chain = true)
public class TenderObjection {
    private String at;
    private String reason;
    private String result;
}