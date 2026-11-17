package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrReminderRule;
import org.flowengine.hr.domain.core.repository.HrReminderRuleRepository;
import org.flowengine.infrastructure.hr.mapper.HrReminderRuleMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 人事提醒规则（每类型一条）仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrReminderRuleRepositoryImpl implements HrReminderRuleRepository {

    private final HrReminderRuleMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrReminderRule selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrReminderRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrReminderRule::getId, id)
                .eq(HrReminderRule::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrReminderRule> selectPage(int pageNum, int pageSize, HrReminderRule condition) {
        LambdaQueryWrapper<HrReminderRule> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrReminderRule::getCreateTime).orderByDesc(HrReminderRule::getId);
        Page<HrReminderRule> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrReminderRule entity) {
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
    public int updateById(HrReminderRule entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrReminderRule> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrReminderRule::getId, entity.getId())
                .eq(HrReminderRule::getRevision, entity.getRevision())
                .eq(HrReminderRule::getDelFlag, NOT_DELETED)
                .set(HrReminderRule::getRevision, entity.getRevision() + 1)
                .set(HrReminderRule::getUpdateTime, LocalDateTime.now())
                .set(HrReminderRule::getKind, entity.getKind())
                .set(HrReminderRule::getAheadDays, entity.getAheadDays())
                .set(HrReminderRule::getEnabled, entity.getEnabled())
                .set(HrReminderRule::getRemark, entity.getRemark())
                .set(HrReminderRule::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrReminderRule> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrReminderRule::getId, ids)
                .eq(HrReminderRule::getDelFlag, NOT_DELETED)
                .set(HrReminderRule::getDelFlag, DELETED)
                .set(HrReminderRule::getUpdateBy, operator)
                .set(HrReminderRule::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrReminderRule> buildWrapper(HrReminderRule condition) {
        LambdaQueryWrapper<HrReminderRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrReminderRule::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(StringUtils.isNotBlank(condition.getKind()), HrReminderRule::getKind, condition.getKind())
                .eq(condition.getEnabled() != null, HrReminderRule::getEnabled, condition.getEnabled());
        return wrapper;
    }
}
