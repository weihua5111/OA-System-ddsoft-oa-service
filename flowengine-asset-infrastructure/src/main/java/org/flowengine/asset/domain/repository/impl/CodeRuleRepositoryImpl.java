package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.CodeRule;
import org.flowengine.asset.domain.model.repository.CodeRuleRepository;
import org.flowengine.infrastructure.asset.mapper.CodeRuleMapper;
import org.flowengine.infrastructure.asset.persistence.CodeRulePO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class CodeRuleRepositoryImpl implements CodeRuleRepository {

    private final CodeRuleMapper mapper;

    @Override
    public Optional<CodeRule> findAny(String tenantId) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<CodeRulePO>()
                .eq(CodeRulePO::getTenantId, tenantId)
                .eq(CodeRulePO::getDelFlag, "0")
                .orderByAsc(CodeRulePO::getId)
                .last("LIMIT 1")))
                .map(po -> PoBridge.toDomain(po, CodeRule.class));
    }

    @Override
    public CodeRule save(CodeRule rule) {
        CodeRulePO po = PoBridge.toPo(rule, CodeRulePO.class);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            int expected = rule.getRevision() == null ? 0 : rule.getRevision();
            if (RevisionWriter.update(mapper, po, expected) == 0) {
                throw new ServiceException("[ASSET_005] 编码规则已被他人修改，请刷新后重试");
            }
        }
        rule.setId(po.getId());
        return rule;
    }
}
