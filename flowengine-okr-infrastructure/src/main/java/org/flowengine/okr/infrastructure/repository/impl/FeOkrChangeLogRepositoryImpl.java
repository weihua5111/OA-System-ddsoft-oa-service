package org.flowengine.okr.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrChangeLog;
import org.flowengine.okr.domain.repository.FeOkrChangeLogRepository;
import org.flowengine.okr.infrastructure.mapper.FeOkrChangeLogMapper;
import org.flowengine.okr.infrastructure.persistence.FeOkrChangeLogPO;
import org.flowengine.okr.infrastructure.persistence.converter.FeOkrChangeLogConverter;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 变更留痕仓储实现。
 * 20261010-chenweihua：只增不改 —— 本类<b>不实现</b>任何 update/delete，
 * 留痕一旦可改就失去证据意义。
 */
@RequiredArgsConstructor
@Repository
public class FeOkrChangeLogRepositoryImpl implements FeOkrChangeLogRepository {

    private final FeOkrChangeLogMapper mapper;

    private static final String NOT_DELETED = "0";

    @Override
    public List<FeOkrChangeLog> selectByTarget(String targetType, Long targetId) {
        if (StringUtils.isBlank(targetType) || targetId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrChangeLogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrChangeLogPO::getTargetType, targetType)
                .eq(FeOkrChangeLogPO::getTargetId, targetId)
                .eq(FeOkrChangeLogPO::getDelFlag, NOT_DELETED)
                .orderByDesc(FeOkrChangeLogPO::getCreateTime)
                .orderByDesc(FeOkrChangeLogPO::getId);
        return mapper.selectList(wrapper).stream().map(FeOkrChangeLogConverter::toDomain).toList();
    }

    @Override
    public List<FeOkrChangeLog> selectByCycleId(Long cycleId) {
        if (cycleId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrChangeLogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrChangeLogPO::getCycleId, cycleId)
                .eq(FeOkrChangeLogPO::getDelFlag, NOT_DELETED)
                .orderByDesc(FeOkrChangeLogPO::getCreateTime)
                .orderByDesc(FeOkrChangeLogPO::getId);
        return mapper.selectList(wrapper).stream().map(FeOkrChangeLogConverter::toDomain).toList();
    }

    @Override
    public PageResult<FeOkrChangeLog> selectPage(int pageNum, int pageSize, Long cycleId, String targetType,
                                                  Long targetId, String action) {
        LambdaQueryWrapper<FeOkrChangeLogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrChangeLogPO::getDelFlag, NOT_DELETED)
                .eq(cycleId != null, FeOkrChangeLogPO::getCycleId, cycleId)
                .eq(StringUtils.isNotBlank(targetType), FeOkrChangeLogPO::getTargetType, targetType)
                .eq(targetId != null, FeOkrChangeLogPO::getTargetId, targetId)
                .eq(StringUtils.isNotBlank(action), FeOkrChangeLogPO::getAction, action)
                .orderByDesc(FeOkrChangeLogPO::getCreateTime)
                .orderByDesc(FeOkrChangeLogPO::getId);
        Page<FeOkrChangeLogPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeOkrChangeLogConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FeOkrChangeLog changeLog) {
        FeOkrChangeLogPO po = FeOkrChangeLogConverter.toPO(changeLog);
        mapper.insert(po);
        changeLog.setId(po.getId());
        return changeLog.getId();
    }
}
