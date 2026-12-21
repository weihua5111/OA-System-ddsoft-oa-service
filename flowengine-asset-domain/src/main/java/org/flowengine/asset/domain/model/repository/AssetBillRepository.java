package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetBill;
import org.flowengine.asset.domain.model.entity.AssetBillItem;
import org.flowengine.asset.domain.model.query.BillQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Optional;

public interface AssetBillRepository {

    AssetBill save(AssetBill bill);

    Optional<AssetBill> findById(String tenantId, Long id);

    Optional<AssetBill> findByBillNo(String tenantId, String billNo);

    PageResult<AssetBill> selectPage(String tenantId, int pageNum, int pageSize, BillQuery query);

    List<AssetBillItem> findItems(String tenantId, Long billId);

    List<AssetBill> findByIds(String tenantId, List<Long> ids);

    AssetBillItem saveItem(AssetBillItem item);
}
