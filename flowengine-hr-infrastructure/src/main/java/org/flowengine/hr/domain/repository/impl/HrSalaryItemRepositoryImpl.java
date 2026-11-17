package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSalaryItem;
import org.flowengine.hr.domain.payroll.repository.HrSalaryItemRepository;
import org.flowengine.infrastructure.hr.mapper.HrSalaryItemMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 薪资项仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrSalaryItemRepositoryImpl implements HrSalaryItemRepository {

    private final HrSalaryItemMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrSalaryItem selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrSalaryItem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSalaryItem::getId, id)
                .eq(HrSalaryItem::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrSalaryItem> selectPage(int pageNum, int pageSize, HrSalaryItem condition) {
        LambdaQueryWrapper<HrSalaryItem> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrSalaryItem::getCreateTime).orderByDesc(HrSalaryItem::getId);
        Page<HrSalaryItem> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrSalaryItem entity) {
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
    public int updateById(HrSalaryItem entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrSalaryItem> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrSalaryItem::getId, entity.getId())
                .eq(HrSalaryItem::getRevision, entity.getRevision())
                .eq(HrSalaryItem::getDelFlag, NOT_DELETED)
                .set(HrSalaryItem::getRevision, entity.getRevision() + 1)
                .set(HrSalaryItem::getUpdateTime, LocalDateTime.now())
                .set(HrSalaryItem::getStructureId, entity.getStructureId())
                .set(HrSalaryItem::getName, entity.getName())
                .set(HrSalaryItem::getKind, entity.getKind())
                .set(HrSalaryItem::getTaxable, entity.getTaxable())
                .set(HrSalaryItem::getSocialBase, entity.getSocialBase())
                .set(HrSalaryItem::getFormula, entity.getFormula())
                .set(HrSalaryItem::getAmount, entity.getAmount())
                .set(HrSalaryItem::getRemark, entity.getRemark())
                .set(HrSalaryItem::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrSalaryItem> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrSalaryItem::getId, ids)
                .eq(HrSalaryItem::getDelFlag, NOT_DELETED)
                .set(HrSalaryItem::getDelFlag, DELETED)
                .set(HrSalaryItem::getUpdateBy, operator)
                .set(HrSalaryItem::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<HrSalaryItem> selectByStructureId(Long structureId) {
        if (structureId == null) {
            return List.of();
        }
        LambdaQueryWrapper<HrSalaryItem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSalaryItem::getStructureId, structureId)
                .eq(HrSalaryItem::getDelFlag, NOT_DELETED)
                .orderByAsc(HrSalaryItem::getId);
        return mapper.selectList(wrapper);
    }

    private LambdaQueryWrapper<HrSalaryItem> buildWrapper(HrSalaryItem condition) {
        LambdaQueryWrapper<HrSalaryItem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSalaryItem::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getStructureId() != null, HrSalaryItem::getStructureId, condition.getStructureId())
                .like(StringUtils.isNotBlank(condition.getName()), HrSalaryItem::getName, condition.getName())
                .eq(StringUtils.isNotBlank(condition.getKind()), HrSalaryItem::getKind, condition.getKind())
                .eq(condition.getTaxable() != null, HrSalaryItem::getTaxable, condition.getTaxable())
                .eq(condition.getSocialBase() != null, HrSalaryItem::getSocialBase, condition.getSocialBase());
        return wrapper;
    }
}
