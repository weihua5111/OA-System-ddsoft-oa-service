package org.flowengine.system.integration;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.service.PromptSkillActionPort;
import org.flowengine.workai.domain.port.PromptResolvePort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * WorkAi Prompt/Skill 解析端口 → D1-12-02 Prompt/Skill 注册中心适配器。
 *
 * <p>委托 {@link PromptSkillActionPort#resolveForRuntime} 按 code 解析已评测通过的
 * ACTIVE/GRAY 版本，并由 system 侧把 version/checksum 落入
 * {@code sys_ops_action_event(prompt.resolve)} 追踪。解析器缺失、租户上下文缺失、
 * 无已发布版本或任一步骤失败时返回 {@code null}，调用方必须回落到原有默认提示词，
 * 不得静默伪装为已解析版本。
 */
@Slf4j
@Component
public class WorkAiPromptResolveAdapter implements PromptResolvePort {

    private final PromptSkillActionPort delegate;

    @Autowired
    public WorkAiPromptResolveAdapter(ObjectProvider<PromptSkillActionPort> delegateProvider) {
        this(delegateProvider == null ? null : delegateProvider.getIfAvailable());
    }

    public WorkAiPromptResolveAdapter(PromptSkillActionPort delegate) {
        this.delegate = delegate;
    }

    @Override
    public Map<String, Object> resolve(String tenantId, String code, String bucketKey) {
        if (code == null || code.isBlank()) {
            return null;
        }
        PromptSkillActionPort port = delegate;
        if (port == null) {
            log.info("[PromptResolve] 解析器未装配，调用方回落默认提示词: code={}", code);
            return null;
        }
        String resolvedTenant = tenantId;
        if (resolvedTenant == null || resolvedTenant.isBlank()) {
            try {
                resolvedTenant = TenantIsolationGuard.requireTenantId();
            } catch (RuntimeException ex) {
                log.info("[PromptResolve] 缺少租户上下文，调用方回落默认提示词: code={}", code);
                return null;
            }
        }
        try {
            Map<String, Object> resolved = port.resolveForRuntime(resolvedTenant.trim(), code.trim(), bucketKey);
            if (resolved == null) {
                log.info("[PromptResolve] 无已发布 Prompt/Skill，调用方回落默认提示词: code={}", code);
                return null;
            }
            Map<String, Object> out = new LinkedHashMap<>(resolved);
            out.put("resolved", true);
            out.put("fallback", false);
            return out;
        } catch (RuntimeException ex) {
            String reason = ex.getMessage() == null ? ex.getClass().getSimpleName()
                    : ex.getMessage().replaceAll("\\s+", " ");
            log.warn("[PromptResolve] 解析失败，调用方回落默认提示词: code={} reason={}", code,
                    reason.length() > 200 ? reason.substring(0, 200) : reason);
            return null;
        }
    }
}
