package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrHandoverItem;
import org.flowengine.hr.domain.core.repository.HrHandoverItemRepository;
import org.flowengine.infrastructure.hr.mapper.HrHandoverItemMapper;
import org.flowengine.infrastructure.hr.persistence.HrHandoverItemPO;
import org.flowengine.infrastructure.hr.persistence.converter.HrHandoverItemConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 离职交接项（离职单子表）仓储实现。
 * 显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * M4 H1：Mapper 挂 HrHandoverItemPO，经 HrHandoverItemConverter 出入；端口签名与 SQL 口径不变。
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
        LambdaQueryWrapper<HrHandoverItemPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrHandoverItemPO::getId, id)
                .eq(HrHandoverItemPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return HrHandoverItemConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<HrHandoverItem> selectPage(int pageNum, int pageSize, HrHandoverItem condition) {
        LambdaQueryWrapper<HrHandoverItemPO> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrHandoverItemPO::getCreateTime).orderByDesc(HrHandoverItemPO::getId);
        Page<HrHandoverItemPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords().stream().map(HrHandoverItemConverter::toDomain).toList(), page.getTotal(), pageNum, pageSize);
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
        HrHandoverItemPO po = HrHandoverItemConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int updateById(HrHandoverItem entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrHandoverItemPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrHandoverItemPO::getId, entity.getId())
                .eq(HrHandoverItemPO::getRevision, entity.getRevision())
                .eq(HrHandoverItemPO::getDelFlag, NOT_DELETED)
                .set(HrHandoverItemPO::getRevision, entity.getRevision() + 1)
                .set(HrHandoverItemPO::getUpdateTime, LocalDateTime.now())
                .set(HrHandoverItemPO::getOffboardingId, entity.getOffboardingId())
                .set(HrHandoverItemPO::getItem, entity.getItem())
                .set(HrHandoverItemPO::getOwner, entity.getOwner())
                .set(HrHandoverItemPO::getDone, entity.getDone())
                .set(HrHandoverItemPO::getRemark, entity.getRemark())
                .set(HrHandoverItemPO::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrHandoverItemPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrHandoverItemPO::getId, ids)
                .eq(HrHandoverItemPO::getDelFlag, NOT_DELETED)
                .set(HrHandoverItemPO::getDelFlag, DELETED)
                .set(HrHandoverItemPO::getUpdateBy, operator)
                .set(HrHandoverItemPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<HrHandoverItem> selectByOffboardingId(Long offboardingId) {
        if (offboardingId == null) {
            return List.of();
        }
        LambdaQueryWrapper<HrHandoverItemPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrHandoverItemPO::getOffboardingId, offboardingId)
                .eq(HrHandoverItemPO::getDelFlag, NOT_DELETED)
                .orderByAsc(HrHandoverItemPO::getId);
        return mapper.selectList(wrapper).stream().map(HrHandoverItemConverter::toDomain).toList();
    }

    private LambdaQueryWrapper<HrHandoverItemPO> buildWrapper(HrHandoverItem condition) {
        LambdaQueryWrapper<HrHandoverItemPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrHandoverItemPO::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getOffboardingId() != null, HrHandoverItemPO::getOffboardingId, condition.getOffboardingId())
                .like(StringUtils.isNotBlank(condition.getItem()), HrHandoverItemPO::getItem, condition.getItem())
                .eq(StringUtils.isNotBlank(condition.getOwner()), HrHandoverItemPO::getOwner, condition.getOwner())
                .eq(condition.getDone() != null, HrHandoverItemPO::getDone, condition.getDone());
        return wrapper;
    }
}
