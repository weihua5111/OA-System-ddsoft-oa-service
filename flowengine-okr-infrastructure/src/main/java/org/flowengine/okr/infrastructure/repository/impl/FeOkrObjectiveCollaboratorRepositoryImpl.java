package org.flowengine.okr.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.okr.domain.entity.FeOkrObjectiveCollaborator;
import org.flowengine.okr.domain.repository.FeOkrObjectiveCollaboratorRepository;
import org.flowengine.okr.infrastructure.mapper.FeOkrObjectiveCollaboratorMapper;
import org.flowengine.okr.infrastructure.persistence.FeOkrObjectiveCollaboratorPO;
import org.flowengine.okr.infrastructure.persistence.converter.FeOkrObjectiveCollaboratorConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 20261107-chenweihua
 * 目标协作人仓储实现。
 *
 * <p>写入采用「全量覆盖」：先按目标软删全部旧关联，再批量插入去重后的新名单。
 * 之所以不做差量增删，是因为前端提交的就是完整名单，差量需要额外的读-比-写，
 * 在并发保存时反而更容易出现遗漏；软删 + 插入配合部分唯一索引，语义清晰且幂等。
 */
@RequiredArgsConstructor
@Repository
public class FeOkrObjectiveCollaboratorRepositoryImpl implements FeOkrObjectiveCollaboratorRepository {

    private final FeOkrObjectiveCollaboratorMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";
    private static final String DEFAULT_TENANT = "000000";

    @Override
    public List<Long> selectUserIdsByObjectiveId(Long objectiveId) {
        if (objectiveId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrObjectiveCollaboratorPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrObjectiveCollaboratorPO::getObjectiveId, objectiveId)
                .eq(FeOkrObjectiveCollaboratorPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeOkrObjectiveCollaboratorPO::getId);
        return mapper.selectList(wrapper).stream()
                .map(FeOkrObjectiveCollaboratorPO::getUserId)
                .filter(Objects::nonNull)
                .toList();
    }

    @Override
    public Map<Long, List<Long>> selectUserIdsByObjectiveIds(Collection<Long> objectiveIds) {
        if (objectiveIds == null || objectiveIds.isEmpty()) {
            return Map.of();
        }
        LambdaQueryWrapper<FeOkrObjectiveCollaboratorPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeOkrObjectiveCollaboratorPO::getObjectiveId, objectiveIds)
                .eq(FeOkrObjectiveCollaboratorPO::getDelFlag, NOT_DELETED);
        Map<Long, List<Long>> grouped = new LinkedHashMap<>();
        for (FeOkrObjectiveCollaboratorPO po : mapper.selectList(wrapper)) {
            if (po.getObjectiveId() == null || po.getUserId() == null) {
                continue;
            }
            grouped.computeIfAbsent(po.getObjectiveId(), k -> new ArrayList<>()).add(po.getUserId());
        }
        return grouped;
    }

    @Override
    public List<Long> selectObjectiveIdsByUserId(Long userId) {
        if (userId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrObjectiveCollaboratorPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrObjectiveCollaboratorPO::getUserId, userId)
                .eq(FeOkrObjectiveCollaboratorPO::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper).stream()
                .map(FeOkrObjectiveCollaboratorPO::getObjectiveId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }

    @Override
    public boolean exists(Long objectiveId, Long userId) {
        if (objectiveId == null || userId == null) {
            return false;
        }
        LambdaQueryWrapper<FeOkrObjectiveCollaboratorPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrObjectiveCollaboratorPO::getObjectiveId, objectiveId)
                .eq(FeOkrObjectiveCollaboratorPO::getUserId, userId)
                .eq(FeOkrObjectiveCollaboratorPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper) != null;
    }

    @Override
    public void replace(Long objectiveId, List<Long> userIds) {
        if (objectiveId == null) {
            return;
        }
        // 先软删旧关联：部分唯一索引只约束 del_flag='0'，删后同一用户可以重新添加
        LambdaUpdateWrapper<FeOkrObjectiveCollaboratorPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeOkrObjectiveCollaboratorPO::getObjectiveId, objectiveId)
                .eq(FeOkrObjectiveCollaboratorPO::getDelFlag, NOT_DELETED)
                .set(FeOkrObjectiveCollaboratorPO::getDelFlag, DELETED)
                .set(FeOkrObjectiveCollaboratorPO::getUpdateTime, LocalDateTime.now());
        mapper.update(null, wrapper);

        if (userIds == null || userIds.isEmpty()) {
            return;
        }
        for (Long userId : new java.util.LinkedHashSet<>(userIds)) {
            if (userId == null) {
                continue;
            }
            FeOkrObjectiveCollaborator entity = new FeOkrObjectiveCollaborator()
                    .setObjectiveId(objectiveId)
                    .setUserId(userId)
                    .setDelFlag(NOT_DELETED)
                    .setTenantId(DEFAULT_TENANT)
                    .setVersion(0);
            mapper.insert(FeOkrObjectiveCollaboratorConverter.toPO(entity));
        }
    }
}
