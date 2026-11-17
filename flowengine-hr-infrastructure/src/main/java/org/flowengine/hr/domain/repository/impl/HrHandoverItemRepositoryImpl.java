package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrHandoverItem;
import org.flowengine.hr.domain.core.repository.HrHandoverItemRepository;
import org.flowengine.infrastructure.hr.mapper.HrHandoverItemMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 离职交接项（离职单子表）仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrHandoverItemRepositoryImpl implements HrHandoverItemRepository {

    private final HrHandoverItemMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrHandoverItem selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrHandoverItem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrHandoverItem::getId, id)
                .eq(HrHandoverItem::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrHandoverItem> selectPage(int pageNum, int pageSize, HrHandoverItem condition) {
        LambdaQueryWrapper<HrHandoverItem> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrHandoverItem::getCreateTime).orderByDesc(HrHandoverItem::getId);
        Page<HrHandoverItem> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrHandoverItem entity) {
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
    public int updateById(HrHandoverItem entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrHandoverItem> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrHandoverItem::getId, entity.getId())
                .eq(HrHandoverItem::getRevision, entity.getRevision())
                .eq(HrHandoverItem::getDelFlag, NOT_DELETED)
                .set(HrHandoverItem::getRevision, entity.getRevision() + 1)
                .set(HrHandoverItem::getUpdateTime, LocalDateTime.now())
                .set(HrHandoverItem::getOffboardingId, entity.getOffboardingId())
                .set(HrHandoverItem::getItem, entity.getItem())
                .set(HrHandoverItem::getOwner, entity.getOwner())
                .set(HrHandoverItem::getDone, entity.getDone())
                .set(HrHandoverItem::getRemark, entity.getRemark())
                .set(HrHandoverItem::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrHandoverItem> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrHandoverItem::getId, ids)
                .eq(HrHandoverItem::getDelFlag, NOT_DELETED)
                .set(HrHandoverItem::getDelFlag, DELETED)
                .set(HrHandoverItem::getUpdateBy, operator)
                .set(HrHandoverItem::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<HrHandoverItem> selectByOffboardingId(Long offboardingId) {
        if (offboardingId == null) {
            return List.of();
        }
        LambdaQueryWrapper<HrHandoverItem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrHandoverItem::getOffboardingId, offboardingId)
                .eq(HrHandoverItem::getDelFlag, NOT_DELETED)
                .orderByAsc(HrHandoverItem::getId);
        return mapper.selectList(wrapper);
    }

    private LambdaQueryWrapper<HrHandoverItem> buildWrapper(HrHandoverItem condition) {
        LambdaQueryWrapper<HrHandoverItem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrHandoverItem::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getOffboardingId() != null, HrHandoverItem::getOffboardingId, condition.getOffboardingId())
                .like(StringUtils.isNotBlank(condition.getItem()), HrHandoverItem::getItem, condition.getItem())
                .eq(StringUtils.isNotBlank(condition.getOwner()), HrHandoverItem::getOwner, condition.getOwner())
                .eq(condition.getDone() != null, HrHandoverItem::getDone, condition.getDone());
        return wrapper;
    }
}
