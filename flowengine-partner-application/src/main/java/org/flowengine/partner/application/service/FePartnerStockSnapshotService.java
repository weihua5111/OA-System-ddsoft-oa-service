package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerStockSnapshotCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerStockSnapshot;
import org.flowengine.partner.domain.query.FePartnerStockSnapshotQuery;

import java.util.List;

/**
 * 库存快照应用服务（契约 04 卷通用资源 stockSnapshot / 附录 A.53，owner 档）。
 * 20261116-chenweihua：value 为库存价值（万元）；列表与单条操作均做 scope 收敛。
 */
public interface FePartnerStockSnapshotService {

    PageResult<FePartnerStockSnapshot> page(int pageNum, int pageSize, FePartnerStockSnapshotQuery query);

    FePartnerStockSnapshot detail(Long id);

    Long create(PartnerStockSnapshotCmd cmd);

    void update(PartnerStockSnapshotCmd cmd);

    void remove(List<Long> ids);
}