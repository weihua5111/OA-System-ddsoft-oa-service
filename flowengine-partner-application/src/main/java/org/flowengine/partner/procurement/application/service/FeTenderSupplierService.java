package org.flowengine.partner.procurement.application.service;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderSupplier;
import org.flowengine.partner.procurement.domain.query.FeTenderSupplierQuery;

import java.util.List;

/**
 * 投标供应商应用服务（契约 06 卷 §6.5.1 读 + §6.5.3 主档 CRUD）。20261117-chenweihua。
 */
public interface FeTenderSupplierService {

    PageResult<FeTenderSupplier> pageSupplier(int pageNum, int pageSize, FeTenderSupplierQuery query);

    Long createSupplier(FeTenderSupplier entity);

    void updateSupplier(FeTenderSupplier entity);

    void deleteSupplier(List<Long> ids);
}