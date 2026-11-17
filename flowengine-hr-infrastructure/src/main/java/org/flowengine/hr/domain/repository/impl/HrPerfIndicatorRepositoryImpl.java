package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrPerfIndicator;
import org.flowengine.hr.domain.talent.repository.HrPerfIndicatorRepository;
import org.flowengine.infrastructure.hr.mapper.HrPerfIndicatorMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 绩效指标仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * 权重区间校验由应用层（PP2 靶）。
 */
@RequiredArgsConstructor
@Repository
public class HrPerfIndicatorRepositoryImpl implements HrPerfIndicatorRepository {

    private final HrPerfIndicatorMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrPerfIndicator selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrPerfIndicator> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrPerfIndicator::getId, id)
                .eq(HrPerfIndicator::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrPerfIndicator> selectPage(int pageNum, int pageSize, HrPerfIndicator condition) {
        LambdaQueryWrapper<HrPerfIndicator> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrPerfIndicator::getCreateTime).orderByDesc(HrPerfIndicator::getId);
        Page<HrPerfIndicator> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrPerfIndicator entity) {
        if (entity.getDelFlag() == null) {
            entity.setDelFlag(NOT_DELETED);
        }
        if (entity.getRevision() == null) {
            entity.setRevision(0);
        }
        if (entity.getCreateTime() == null) {
            entity.setCreateTime(LocalDateTime.now());
        }
        mapper.insert(entity);
        return entity.getId();
    }

    @Override
    public int updateById(HrPerfIndicator entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrPerfIndicator> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrPerfIndicator::getId, entity.getId())
                .eq(HrPerfIndicator::getRevision, entity.getRevision())
                .eq(HrPerfIndicator::getDelFlag, NOT_DELETED)
                .set(HrPerfIndicator::getRevision, entity.getRevision() + 1)
                .set(HrPerfIndicator::getUpdateTime, LocalDateTime.now())
                .set(HrPerfIndicator::getName, entity.getName())
                .set(HrPerfIndicator::getDefinition, entity.getDefinition())
                .set(HrPerfIndicator::getDataSource, entity.getDataSource())
                .set(HrPerfIndicator::getWeightMin, entity.getWeightMin())
                .set(HrPerfIndicator::getWeightMax, entity.getWeightMax())
                .set(HrPerfIndicator::getSequence, entity.getSequence())
                .set(HrPerfIndicator::getRemark, entity.getRemark())
                .set(HrPerfIndicator::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrPerfIndicator> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrPerfIndicator::getId, ids)
                .eq(HrPerfIndicator::getDelFlag, NOT_DELETED)
                .set(HrPerfIndicator::getDelFlag, DELETED)
                .set(HrPerfIndicator::getUpdateBy, operator)
                .set(HrPerfIndicator::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrPerfIndicator> buildWrapper(HrPerfIndicator condition) {
        LambdaQueryWrapper<HrPerfIndicator> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrPerfIndicator::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(StringUtils.isNotBlank(condition.getName()), HrPerfIndicator::getName, condition.getName())
                .eq(StringUtils.isNotBlank(condition.getDataSource()), HrPerfIndicator::getDataSource, condition.getDataSource())
                .eq(StringUtils.isNotBlank(condition.getSequence()), HrPerfIndicator::getSequence, condition.getSequence());
        return wrapper;
    }
}
