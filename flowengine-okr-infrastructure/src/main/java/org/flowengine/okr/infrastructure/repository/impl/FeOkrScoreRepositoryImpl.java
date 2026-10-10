package org.flowengine.okr.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrScore;
import org.flowengine.okr.domain.repository.FeOkrScoreRepository;
import org.flowengine.okr.infrastructure.mapper.FeOkrScoreMapper;
import org.flowengine.okr.infrastructure.persistence.FeOkrScorePO;
import org.flowengine.okr.infrastructure.persistence.converter.FeOkrScoreConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 评分仓储实现。
 * 20261010-chenweihua：deleteByKeyResultId 用于「重新结算」清旧分 —— 物理删除而非软删，
 * 因为重新结算被视为「同一次结算的修正」，留多条历史分会让「这条 KR 到底几分」出现歧义；
 * 真正的历史追踪由 fe_okr_change_log 承担。
 */
@RequiredArgsConstructor
@Repository
public class FeOkrScoreRepositoryImpl implements FeOkrScoreRepository {

    private final FeOkrScoreMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public FeOkrScore selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeOkrScorePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrScorePO::getId, id)
                .eq(FeOkrScorePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeOkrScoreConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeOkrScore> selectByCycleId(Long cycleId) {
        if (cycleId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrScorePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrScorePO::getCycleId, cycleId)
                .eq(FeOkrScorePO::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper).stream().map(FeOkrScoreConverter::toDomain).toList();
    }

    @Override
    public FeOkrScore selectByKeyResultId(Long keyResultId) {
        if (keyResultId == null) {
            return null;
        }
        LambdaQueryWrapper<FeOkrScorePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrScorePO::getKeyResultId, keyResultId)
                .eq(FeOkrScorePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeOkrScoreConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeOkrScore> selectByKeyResultIds(Collection<Long> keyResultIds) {
        if (keyResultIds == null || keyResultIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrScorePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeOkrScorePO::getKeyResultId, keyResultIds)
                .eq(FeOkrScorePO::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper).stream().map(FeOkrScoreConverter::toDomain).toList();
    }

    @Override
    public PageResult<FeOkrScore> selectPage(int pageNum, int pageSize, Long cycleId, String targetType, Long deptId) {
        LambdaQueryWrapper<FeOkrScorePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrScorePO::getDelFlag, NOT_DELETED)
                .eq(cycleId != null, FeOkrScorePO::getCycleId, cycleId)
                .eq(StringUtils.isNotBlank(targetType), FeOkrScorePO::getTargetType, targetType)
                .eq(deptId != null, FeOkrScorePO::getDeptId, deptId)
                .orderByDesc(FeOkrScorePO::getId);
        Page<FeOkrScorePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeOkrScoreConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FeOkrScore score) {
        FeOkrScorePO po = FeOkrScoreConverter.toPO(score);
        mapper.insert(po);
        score.setId(po.getId());
        return score.getId();
    }

    @Override
    public int update(FeOkrScore score) {
        return mapper.updateById(FeOkrScoreConverter.toPO(score));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeOkrScorePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeOkrScorePO::getId, id)
                .eq(FeOkrScorePO::getDelFlag, NOT_DELETED)
                .set(FeOkrScorePO::getDelFlag, DELETED)
                .set(FeOkrScorePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByKeyResultId(Long keyResultId) {
        if (keyResultId == null) {
            return 0;
        }
        LambdaQueryWrapper<FeOkrScorePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrScorePO::getKeyResultId, keyResultId);
        // 物理删除：重新结算是同一次结算的修正，留多条会让「这条 KR 几分」出现歧义
        return mapper.delete(wrapper);
    }
}
