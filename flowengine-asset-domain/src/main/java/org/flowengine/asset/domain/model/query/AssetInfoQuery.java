package org.flowengine.asset.domain.model.query;

import java.util.List;

/**
 * 台账筛选条件。20261219-chenweihua：categoryId/locationId 由应用层展开子树后传入 ID 集合，
 * 仓储只做一次 IN 查询，避免逐层递归查库。
 */
public record AssetInfoQuery(
        String keyword, Long categoryId, Long deptId, Long locationId,
        String status, String useStatus, Long ownerUserId, String criticality,
        String sort, List<Long> categoryIds, List<Long> locationIds) {
}
