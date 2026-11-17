package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrTalent;
import org.flowengine.hr.domain.core.repository.HrTalentRepository;
import org.flowengine.infrastructure.hr.mapper.HrTalentMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 人才库仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrTalentRepositoryImpl implements HrTalentRepository {

    private final HrTalentMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrTalent selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrTalent> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTalent::getId, id)
                .eq(HrTalent::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrTalent> selectPage(int pageNum, int pageSize, HrTalent condition) {
        LambdaQueryWrapper<HrTalent> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrTalent::getCreateTime).orderByDesc(HrTalent::getId);
        Page<HrTalent> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrTalent entity) {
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
    public int updateById(HrTalent entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrTalent> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrTalent::getId, entity.getId())
                .eq(HrTalent::getRevision, entity.getRevision())
                .eq(HrTalent::getDelFlag, NOT_DELETED)
                .set(HrTalent::getRevision, entity.getRevision() + 1)
                .set(HrTalent::getUpdateTime, LocalDateTime.now())
                .set(HrTalent::getName, entity.getName())
                .set(HrTalent::getSource, entity.getSource())
                .set(HrTalent::getUserId, entity.getUserId())
                .set(HrTalent::getTags, entity.getTags())
                .set(HrTalent::getPerformance, entity.getPerformance())
                .set(HrTalent::getPotential, entity.getPotential())
                .set(HrTalent::getRemark, entity.getRemark())
                .set(HrTalent::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrTalent> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrTalent::getId, ids)
                .eq(HrTalent::getDelFlag, NOT_DELETED)
                .set(HrTalent::getDelFlag, DELETED)
                .set(HrTalent::getUpdateBy, operator)
                .set(HrTalent::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrTalent> buildWrapper(HrTalent condition) {
        LambdaQueryWrapper<HrTalent> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTalent::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .like(StringUtils.isNotBlank(condition.getName()), HrTalent::getName, condition.getName())
                .eq(StringUtils.isNotBlank(condition.getSource()), HrTalent::getSource, condition.getSource())
                .eq(condition.getUserId() != null, HrTalent::getUserId, condition.getUserId())
                .eq(StringUtils.isNotBlank(condition.getPerformance()), HrTalent::getPerformance, condition.getPerformance())
                .eq(StringUtils.isNotBlank(condition.getPotential()), HrTalent::getPotential, condition.getPotential());
        return wrapper;
    }
}
