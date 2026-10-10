package org.flowengine.okr.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrBlocker;
import org.flowengine.okr.domain.enums.BlockerStatusEnum;
import org.flowengine.okr.domain.repository.FeOkrBlockerRepository;
import org.flowengine.okr.infrastructure.mapper.FeOkrBlockerMapper;
import org.flowengine.okr.infrastructure.persistence.FeOkrBlockerPO;
import org.flowengine.okr.infrastructure.persistence.converter.FeOkrBlockerConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 阻塞项仓储实现。
 * 20261010-chenweihua：selectOpenByCycle 只捞未了结（open/resolving），
 * 已解决的不继续占风险看板 —— 看板要的是「现在需要管的事」，不是历史清单。
 */
@RequiredArgsConstructor
@Repository
public class FeOkrBlockerRepositoryImpl implements FeOkrBlockerRepository {

    private final FeOkrBlockerMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public FeOkrBlocker selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeOkrBlockerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrBlockerPO::getId, id)
                .eq(FeOkrBlockerPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeOkrBlockerConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeOkrBlocker> selectByKeyResultId(Long keyResultId) {
        if (keyResultId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrBlockerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrBlockerPO::getKeyResultId, keyResultId)
                .eq(FeOkrBlockerPO::getDelFlag, NOT_DELETED)
                .orderByDesc(FeOkrBlockerPO::getId);
        return mapper.selectList(wrapper).stream().map(FeOkrBlockerConverter::toDomain).toList();
    }

    @Override
    public List<FeOkrBlocker> selectByKeyResultIds(Collection<Long> keyResultIds) {
        if (keyResultIds == null || keyResultIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrBlockerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeOkrBlockerPO::getKeyResultId, keyResultIds)
                .eq(FeOkrBlockerPO::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper).stream().map(FeOkrBlockerConverter::toDomain).toList();
    }

    @Override
    public List<FeOkrBlocker> selectOpenByCycle(Long cycleId, Long deptId) {
        if (cycleId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrBlockerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrBlockerPO::getCycleId, cycleId)
                .in(FeOkrBlockerPO::getStatus,
                        BlockerStatusEnum.OPEN.getCode(), BlockerStatusEnum.RESOLVING.getCode())
                .eq(deptId != null, FeOkrBlockerPO::getDeptId, deptId)
                .eq(FeOkrBlockerPO::getDelFlag, NOT_DELETED)
                .orderByDesc(FeOkrBlockerPO::getSeverity)
                .orderByAsc(FeOkrBlockerPO::getDueDate);
        return mapper.selectList(wrapper).stream().map(FeOkrBlockerConverter::toDomain).toList();
    }

    @Override
    public PageResult<FeOkrBlocker> selectPage(int pageNum, int pageSize, Long cycleId, Long keyResultId,
                                                String status, String severity) {
        LambdaQueryWrapper<FeOkrBlockerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrBlockerPO::getDelFlag, NOT_DELETED)
                .eq(cycleId != null, FeOkrBlockerPO::getCycleId, cycleId)
                .eq(keyResultId != null, FeOkrBlockerPO::getKeyResultId, keyResultId)
                .eq(StringUtils.isNotBlank(status), FeOkrBlockerPO::getStatus, status)
                .eq(StringUtils.isNotBlank(severity), FeOkrBlockerPO::getSeverity, severity)
                .orderByDesc(FeOkrBlockerPO::getId);
        Page<FeOkrBlockerPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeOkrBlockerConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FeOkrBlocker blocker) {
        FeOkrBlockerPO po = FeOkrBlockerConverter.toPO(blocker);
        mapper.insert(po);
        blocker.setId(po.getId());
        return blocker.getId();
    }

    @Override
    public int update(FeOkrBlocker blocker) {
        return mapper.updateById(FeOkrBlockerConverter.toPO(blocker));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeOkrBlockerPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeOkrBlockerPO::getId, id)
                .eq(FeOkrBlockerPO::getDelFlag, NOT_DELETED)
                .set(FeOkrBlockerPO::getDelFlag, DELETED)
                .set(FeOkrBlockerPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
