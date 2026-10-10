package org.flowengine.okr.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.infrastructure.mapper.FeOkrKeyResultMapper;
import org.flowengine.okr.infrastructure.persistence.FeOkrKeyResultPO;
import org.flowengine.okr.infrastructure.persistence.converter.FeOkrKeyResultConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * KR 仓储实现。
 * 20261010-chenweihua：selectByObjectiveIds 用于统计页批量装配，避免「一页 20 个目标 × 每目标查一次 KR」的 N+1。
 */
@RequiredArgsConstructor
@Repository
public class FeOkrKeyResultRepositoryImpl implements FeOkrKeyResultRepository {

    private final FeOkrKeyResultMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public FeOkrKeyResult selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeOkrKeyResultPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrKeyResultPO::getId, id)
                .eq(FeOkrKeyResultPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeOkrKeyResultConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeOkrKeyResult> selectByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrKeyResultPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeOkrKeyResultPO::getId, ids)
                .eq(FeOkrKeyResultPO::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper).stream().map(FeOkrKeyResultConverter::toDomain).toList();
    }

    @Override
    public List<FeOkrKeyResult> selectByObjectiveId(Long objectiveId) {
        if (objectiveId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrKeyResultPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrKeyResultPO::getObjectiveId, objectiveId)
                .eq(FeOkrKeyResultPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeOkrKeyResultPO::getSortOrder)
                .orderByAsc(FeOkrKeyResultPO::getId);
        return mapper.selectList(wrapper).stream().map(FeOkrKeyResultConverter::toDomain).toList();
    }

    @Override
    public List<FeOkrKeyResult> selectByObjectiveIds(Collection<Long> objectiveIds) {
        if (objectiveIds == null || objectiveIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrKeyResultPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeOkrKeyResultPO::getObjectiveId, objectiveIds)
                .eq(FeOkrKeyResultPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeOkrKeyResultPO::getObjectiveId)
                .orderByAsc(FeOkrKeyResultPO::getSortOrder);
        return mapper.selectList(wrapper).stream().map(FeOkrKeyResultConverter::toDomain).toList();
    }

    @Override
    public List<FeOkrKeyResult> selectByCycleId(Long cycleId) {
        if (cycleId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrKeyResultPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrKeyResultPO::getCycleId, cycleId)
                .eq(FeOkrKeyResultPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeOkrKeyResultPO::getObjectiveId)
                .orderByAsc(FeOkrKeyResultPO::getSortOrder);
        return mapper.selectList(wrapper).stream().map(FeOkrKeyResultConverter::toDomain).toList();
    }

    @Override
    public PageResult<FeOkrKeyResult> selectPage(int pageNum, int pageSize, Long cycleId, Long objectiveId,
                                                  Long ownerId, String status, String keyword) {
        LambdaQueryWrapper<FeOkrKeyResultPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrKeyResultPO::getDelFlag, NOT_DELETED)
                .eq(cycleId != null, FeOkrKeyResultPO::getCycleId, cycleId)
                .eq(objectiveId != null, FeOkrKeyResultPO::getObjectiveId, objectiveId)
                .eq(ownerId != null, FeOkrKeyResultPO::getOwnerId, ownerId)
                .eq(StringUtils.isNotBlank(status), FeOkrKeyResultPO::getStatus, status)
                .like(StringUtils.isNotBlank(keyword), FeOkrKeyResultPO::getTitle, keyword)
                .orderByAsc(FeOkrKeyResultPO::getSortOrder)
                .orderByDesc(FeOkrKeyResultPO::getId);
        Page<FeOkrKeyResultPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeOkrKeyResultConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FeOkrKeyResult keyResult) {
        FeOkrKeyResultPO po = FeOkrKeyResultConverter.toPO(keyResult);
        mapper.insert(po);
        keyResult.setId(po.getId());
        return keyResult.getId();
    }

    @Override
    public int update(FeOkrKeyResult keyResult) {
        return mapper.updateById(FeOkrKeyResultConverter.toPO(keyResult));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeOkrKeyResultPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeOkrKeyResultPO::getId, id)
                .eq(FeOkrKeyResultPO::getDelFlag, NOT_DELETED)
                .set(FeOkrKeyResultPO::getDelFlag, DELETED)
                .set(FeOkrKeyResultPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public long countByObjectiveId(Long objectiveId) {
        if (objectiveId == null) {
            return 0L;
        }
        LambdaQueryWrapper<FeOkrKeyResultPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrKeyResultPO::getObjectiveId, objectiveId)
                .eq(FeOkrKeyResultPO::getDelFlag, NOT_DELETED);
        Long count = mapper.selectCount(wrapper);
        return count == null ? 0L : count;
    }
}
