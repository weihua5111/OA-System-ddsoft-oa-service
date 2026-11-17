package org.flowengine.partner.procurement.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 制度文件列表查询（契约 06 卷 §6.8）。20261117-chenweihua：keyword 编号/名称模糊。
 */
@Data
@Accessors(chain = true)
public class FeTenderDocumentQuery {
    private String keyword;
    private String sort;
    private String orderDirection;
}