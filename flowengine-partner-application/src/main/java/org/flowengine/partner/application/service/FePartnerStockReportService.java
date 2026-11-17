package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerStockReportCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerStockReport;
import org.flowengine.partner.domain.query.FePartnerStockReportQuery;

import java.util.List;

/**
 * 库存报表应用服务（契约 03 卷通用资源 stockReport / 附录 A.40，owner 档）。
 * 20261116-chenweihua：桥接简化形状，通用 CRUD。
 */
public interface FePartnerStockReportService {

    PageResult<FePartnerStockReport> page(int pageNum, int pageSize, FePartnerStockReportQuery query);

    FePartnerStockReport detail(Long id);

    Long create(PartnerStockReportCmd cmd);

    void update(PartnerStockReportCmd cmd);

    void remove(List<Long> ids);
}
