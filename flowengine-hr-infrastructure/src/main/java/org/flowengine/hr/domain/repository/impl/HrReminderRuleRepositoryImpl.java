package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrReminderRule;
import org.flowengine.hr.domain.core.repository.HrReminderRuleRepository;
import org.flowengine.infrastructure.hr.mapper.HrReminderRuleMapper;
import org.flowengine.infrastructure.hr.persistence.HrReminderRulePO;
import org.flowengine.infrastructure.hr.persistence.converter.HrReminderRuleConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 人事提醒规则（每类型一条）仓储实现。
 * 显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * M4 H1：Mapper 挂 HrReminderRulePO，经 HrReminderRuleConverter 出入；端口签名与 SQL 口径不变。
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
        LambdaQueryWrapper<HrReminderRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrReminderRulePO::getId, id)
                .eq(HrReminderRulePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return HrReminderRuleConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<HrReminderRule> selectPage(int pageNum, int pageSize, HrReminderRule condition) {
        LambdaQueryWrapper<HrReminderRulePO> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrReminderRulePO::getCreateTime).orderByDesc(HrReminderRulePO::getId);
        Page<HrReminderRulePO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords().stream().map(HrReminderRuleConverter::toDomain).toList(), page.getTotal(), pageNum, pageSize);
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
        HrReminderRulePO po = HrReminderRuleConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int updateById(HrReminderRule entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrReminderRulePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrReminderRulePO::getId, entity.getId())
                .eq(HrReminderRulePO::getRevision, entity.getRevision())
                .eq(HrReminderRulePO::getDelFlag, NOT_DELETED)
                .set(HrReminderRulePO::getRevision, entity.getRevision() + 1)
                .set(HrReminderRulePO::getUpdateTime, LocalDateTime.now())
                .set(HrReminderRulePO::getKind, entity.getKind())
                .set(HrReminderRulePO::getAheadDays, entity.getAheadDays())
                .set(HrReminderRulePO::getEnabled, entity.getEnabled())
                .set(HrReminderRulePO::getRemark, entity.getRemark())
                .set(HrReminderRulePO::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrReminderRulePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrReminderRulePO::getId, ids)
                .eq(HrReminderRulePO::getDelFlag, NOT_DELETED)
                .set(HrReminderRulePO::getDelFlag, DELETED)
                .set(HrReminderRulePO::getUpdateBy, operator)
                .set(HrReminderRulePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrReminderRulePO> buildWrapper(HrReminderRule condition) {
        LambdaQueryWrapper<HrReminderRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrReminderRulePO::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(StringUtils.isNotBlank(condition.getKind()), HrReminderRulePO::getKind, condition.getKind())
                .eq(condition.getEnabled() != null, HrReminderRulePO::getEnabled, condition.getEnabled());
        return wrapper;
    }
}
