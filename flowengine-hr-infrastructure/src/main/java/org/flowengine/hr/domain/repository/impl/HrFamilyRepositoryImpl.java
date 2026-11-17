package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrFamily;
import org.flowengine.hr.domain.core.repository.HrFamilyRepository;
import org.flowengine.infrastructure.hr.mapper.HrFamilyMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 员工家庭成员仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrFamilyRepositoryImpl implements HrFamilyRepository {

    private final HrFamilyMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrFamily selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrFamily> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrFamily::getId, id)
                .eq(HrFamily::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrFamily> selectPage(int pageNum, int pageSize, HrFamily condition) {
        LambdaQueryWrapper<HrFamily> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrFamily::getCreateTime).orderByDesc(HrFamily::getId);
        Page<HrFamily> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrFamily entity) {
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
    public int updateById(HrFamily entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrFamily> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrFamily::getId, entity.getId())
                .eq(HrFamily::getRevision, entity.getRevision())
                .eq(HrFamily::getDelFlag, NOT_DELETED)
                .set(HrFamily::getRevision, entity.getRevision() + 1)
                .set(HrFamily::getUpdateTime, LocalDateTime.now())
                .set(HrFamily::getUserId, entity.getUserId())
                .set(HrFamily::getName, entity.getName())
                .set(HrFamily::getRelation, entity.getRelation())
                .set(HrFamily::getPhone, entity.getPhone())
                .set(HrFamily::getWorkUnit, entity.getWorkUnit())
                .set(HrFamily::getRemark, entity.getRemark())
                .set(HrFamily::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrFamily> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrFamily::getId, ids)
                .eq(HrFamily::getDelFlag, NOT_DELETED)
                .set(HrFamily::getDelFlag, DELETED)
                .set(HrFamily::getUpdateBy, operator)
                .set(HrFamily::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrFamily> buildWrapper(HrFamily condition) {
        LambdaQueryWrapper<HrFamily> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrFamily::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrFamily::getUserId, condition.getUserId())
                .like(StringUtils.isNotBlank(condition.getName()), HrFamily::getName, condition.getName())
                .eq(StringUtils.isNotBlank(condition.getRelation()), HrFamily::getRelation, condition.getRelation());
        return wrapper;
    }
}
