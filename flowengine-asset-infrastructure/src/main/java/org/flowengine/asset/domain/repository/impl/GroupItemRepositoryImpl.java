package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.GroupItem;
import org.flowengine.asset.domain.model.repository.GroupItemRepository;
import org.flowengine.infrastructure.asset.mapper.GroupItemMapper;
import org.flowengine.infrastructure.asset.persistence.GroupItemPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
@RequiredArgsConstructor
public class GroupItemRepositoryImpl implements GroupItemRepository {

    private final GroupItemMapper mapper;

    @Override
    public void saveAll(String tenantId, Long groupId, List<Long> assetIds, Long operator) {
        if (assetIds == null || assetIds.isEmpty()) {
            return;
        }
        for (Long assetId : assetIds) {
            GroupItemPO po = new GroupItemPO();
            po.setTenantId(tenantId);
            po.setGroupId(groupId);
            po.setAssetId(assetId);
            po.setDelFlag("0");
            po.setRevision(0);
            po.setCreateBy(operator);
            po.setCreateTime(LocalDateTime.now());
            mapper.insert(po);
        }
    }

    @Override
    public List<GroupItem> findByGroupId(String tenantId, Long groupId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<GroupItemPO>()
                .eq(GroupItemPO::getTenantId, tenantId)
                .eq(GroupItemPO::getGroupId, groupId)
                .eq(GroupItemPO::getDelFlag, "0")), GroupItem.class);
    }

    @Override
    public void deleteByGroupId(String tenantId, Long groupId) {
        mapper.update(new GroupItemPO(), new LambdaUpdateWrapper<GroupItemPO>()
                .eq(GroupItemPO::getTenantId, tenantId)
                .eq(GroupItemPO::getGroupId, groupId)
                .eq(GroupItemPO::getDelFlag, "0")
                .set(GroupItemPO::getDelFlag, "1"));
    }

    @Override
    public Map<Long, Integer> countByGroupIds(String tenantId, List<Long> groupIds) {
        Map<Long, Integer> result = new HashMap<>();
        if (groupIds == null || groupIds.isEmpty()) {
            return result;
        }
        for (Map<String, Object> row : mapper.countByGroupIds(tenantId, groupIds)) {
            Object id = row.get("groupId");
            Object count = row.get("cnt");
            if (id instanceof Number groupId && count instanceof Number value) {
                result.put(groupId.longValue(), value.intValue());
            }
        }
        return result;
    }
}
