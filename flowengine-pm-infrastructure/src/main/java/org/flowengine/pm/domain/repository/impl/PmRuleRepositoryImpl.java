package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmRuleMapper;
import org.flowengine.infrastructure.pm.persistence.PmRulePO;
import org.flowengine.infrastructure.pm.persistence.converter.PmRuleConverter;
import org.flowengine.pm.domain.model.entity.PmRule;
import org.flowengine.pm.domain.repository.PmRuleRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_rule 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE。M4 pm P2：Mapper 挂钩 PO，域实体经转换器出入）。 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmRuleRepositoryImpl implements PmRuleRepository {

    private final PmRuleMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmRule selectById(Long id) {
        LambdaQueryWrapper<PmRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmRulePO::getId, id);
        wrapper.eq(PmRulePO::getDelFlag, NOT_DELETED);
        return PmRuleConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmRule> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmRulePO::getId, ids);
        wrapper.eq(PmRulePO::getDelFlag, NOT_DELETED);
        return PmRuleConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmRule> selectEnabledByProjectIdAndTriggerType(Long projectId, String triggerType) {
        LambdaQueryWrapper<PmRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmRulePO::getProjectId, projectId)
               .eq(PmRulePO::getEnabled, "1")
               .eq(PmRulePO::getTriggerType, triggerType);
        wrapper.eq(PmRulePO::getDelFlag, NOT_DELETED);
        return PmRuleConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public int insert(PmRule entity) {
        PmRulePO po = PmRuleConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateWithVersion(PmRule patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmRulePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmRulePO::getId, patch.getId());
        wrapper.eq(PmRulePO::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmRulePO::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, PmRulePO::getProjectId, patch.getProjectId())
               .set(patch.getName() != null, PmRulePO::getName, patch.getName())
               .set(patch.getTriggerType() != null, PmRulePO::getTriggerType, patch.getTriggerType())
               .set(patch.getTriggerConfigJson() != null, PmRulePO::getTriggerConfigJson, patch.getTriggerConfigJson())
               .set(patch.getConditionJson() != null, PmRulePO::getConditionJson, patch.getConditionJson())
               .set(patch.getActionsJson() != null, PmRulePO::getActionsJson, patch.getActionsJson())
               .set(patch.getEnabled() != null, PmRulePO::getEnabled, patch.getEnabled())
               .set(PmRulePO::getUpdateBy, patch.getUpdateBy())
               .set(PmRulePO::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmRulePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmRulePO::getId, ids)
               .eq(PmRulePO::getDelFlag, NOT_DELETED)
               .set(PmRulePO::getDelFlag, DELETED)
               .set(PmRulePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmRule> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmRulePO::getProjectId, projectId);
        wrapper.eq(PmRulePO::getDelFlag, NOT_DELETED);
        return PmRuleConverter.toDomainList(mapper.selectList(wrapper));
    }
}
