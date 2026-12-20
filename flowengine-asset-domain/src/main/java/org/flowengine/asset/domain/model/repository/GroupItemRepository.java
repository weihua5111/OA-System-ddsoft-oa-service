package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.GroupItem;

import java.util.List;
import java.util.Map;

public interface GroupItemRepository {

    void saveAll(String tenantId, Long groupId, List<Long> assetIds, Long operator);

    List<GroupItem> findByGroupId(String tenantId, Long groupId);

    void deleteByGroupId(String tenantId, Long groupId);

    Map<Long, Integer> countByGroupIds(String tenantId, List<Long> groupIds);
}
