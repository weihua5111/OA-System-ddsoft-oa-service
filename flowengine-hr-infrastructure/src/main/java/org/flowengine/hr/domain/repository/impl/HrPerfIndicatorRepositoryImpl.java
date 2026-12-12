package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrPerfIndicator;
import org.flowengine.hr.domain.talent.repository.HrPerfIndicatorRepository;
import org.flowengine.infrastructure.hr.mapper.HrPerfIndicatorMapper;
import org.flowengine.infrastructure.hr.persistence.HrPerfIndicatorPO;
import org.flowengine.infrastructure.hr.persistence.converter.HrPerfIndicatorConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 绩效指标仓储实现。
 * 显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * 权重区间校验由应用层（PP2 靶）。
 * M4 H1：Mapper 挂 HrPerfIndicatorPO，经 HrPerfIndicatorConverter 出入；端口签名与 SQL 口径不变。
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
        LambdaQueryWrapper<HrPerfIndicatorPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrPerfIndicatorPO::getId, id)
                .eq(HrPerfIndicatorPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return HrPerfIndicatorConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<HrPerfIndicator> selectPage(int pageNum, int pageSize, HrPerfIndicator condition) {
        LambdaQueryWrapper<HrPerfIndicatorPO> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrPerfIndicatorPO::getCreateTime).orderByDesc(HrPerfIndicatorPO::getId);
        Page<HrPerfIndicatorPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords().stream().map(HrPerfIndicatorConverter::toDomain).toList(), page.getTotal(), pageNum, pageSize);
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
        HrPerfIndicatorPO po = HrPerfIndicatorConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int updateById(HrPerfIndicator entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrPerfIndicatorPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrPerfIndicatorPO::getId, entity.getId())
                .eq(HrPerfIndicatorPO::getRevision, entity.getRevision())
                .eq(HrPerfIndicatorPO::getDelFlag, NOT_DELETED)
                .set(HrPerfIndicatorPO::getRevision, entity.getRevision() + 1)
                .set(HrPerfIndicatorPO::getUpdateTime, LocalDateTime.now())
                .set(HrPerfIndicatorPO::getName, entity.getName())
                .set(HrPerfIndicatorPO::getDefinition, entity.getDefinition())
                .set(HrPerfIndicatorPO::getDataSource, entity.getDataSource())
                .set(HrPerfIndicatorPO::getWeightMin, entity.getWeightMin())
                .set(HrPerfIndicatorPO::getWeightMax, entity.getWeightMax())
                .set(HrPerfIndicatorPO::getSequence, entity.getSequence())
                .set(HrPerfIndicatorPO::getRemark, entity.getRemark())
                .set(HrPerfIndicatorPO::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrPerfIndicatorPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrPerfIndicatorPO::getId, ids)
                .eq(HrPerfIndicatorPO::getDelFlag, NOT_DELETED)
                .set(HrPerfIndicatorPO::getDelFlag, DELETED)
                .set(HrPerfIndicatorPO::getUpdateBy, operator)
                .set(HrPerfIndicatorPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrPerfIndicatorPO> buildWrapper(HrPerfIndicator condition) {
        LambdaQueryWrapper<HrPerfIndicatorPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrPerfIndicatorPO::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(StringUtils.isNotBlank(condition.getName()), HrPerfIndicatorPO::getName, condition.getName())
                .eq(StringUtils.isNotBlank(condition.getDataSource()), HrPerfIndicatorPO::getDataSource, condition.getDataSource())
                .eq(StringUtils.isNotBlank(condition.getSequence()), HrPerfIndicatorPO::getSequence, condition.getSequence());
        return wrapper;
    }
}
