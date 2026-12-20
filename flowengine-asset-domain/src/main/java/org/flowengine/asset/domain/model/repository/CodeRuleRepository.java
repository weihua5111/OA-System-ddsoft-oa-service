package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.CodeRule;

import java.util.Optional;

public interface CodeRuleRepository {

    Optional<CodeRule> findAny(String tenantId);

    CodeRule save(CodeRule rule);
}
