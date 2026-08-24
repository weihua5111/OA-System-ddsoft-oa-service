package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.user.StepUserType;
import org.flowengine.workflow.domain.model.user.UserResolveContext;
import org.flowengine.workflow.domain.service.UserResolveDomainService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 用户解析应用服务 —— 20260805-P0-fix (#21) 集成 ConditionUserAppService。
 *
 * <p>20260805-P0-fix (#21)：原实现只委托给 {@link UserResolveDomainService}，
 * 但 ConditionUserAppService 一直存在却无人调用。本版本新增：
 * <ul>
 *   <li>CONDITION_USER 类型 → 委托 ConditionUserAppService.resolveConditionUser</li>
 *   <li>事务管理：resolve 全部 @Transactional(readOnly=true)，确保懒加载 formData 时 Session 有效</li>
 * </ul>
 *
 * @author weihua
 * @since 2026-08-05
 */
@Service
@RequiredArgsConstructor
public class UserResolveAppService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(UserResolveAppService.class);

    private final UserResolveDomainService domainService;
    /** 20260805-P0-fix (#21)：条件用户解析注入 */
    private final ConditionUserAppService conditionUserAppService;

    @Transactional(readOnly = true)
    public List<String> resolve(StepUserType type, UserResolveContext ctx) {
        if (type == StepUserType.CONDITION_USER) {
            return resolveConditionUser(ctx);
        }
        return domainService.resolve(type, ctx);
    }

    @Transactional(readOnly = true)
    public List<String> resolve(String typeCode, UserResolveContext ctx) {
        StepUserType type = StepUserType.fromCode(typeCode);
        if (type == null) {
            log.warn("[UserResolve] 未知类型代码: {}", typeCode);
            return java.util.Collections.emptyList();
        }
        return resolve(type, ctx);
    }

    @Transactional(readOnly = true)
    public List<String> mergeParticipantUsers(List<String> sponsorUsers, List<String> participantUsers) {
        return domainService.mergeParticipantUsers(sponsorUsers, participantUsers);
    }

    /**
     * 条件用户解析 —— 20260805-P0-fix (#21) 启用。
     * <p>从 ctx.formData 提取用户配置 JSON，委托 ConditionUserAppService 解析。
     * <p>前端 conditionUser 类型的 config 通常嵌在 ctx 中（前端 toBackendUserItem 会把 condition
     * 整体序列化为列表项的 child 字段）。这里从 ctx.variables.conditionJson 读取（兼容两种存储）。
     */
    private List<String> resolveConditionUser(UserResolveContext ctx) {
        if (ctx == null) return java.util.Collections.emptyList();
        String conditionJson = extractConditionJson(ctx);
        if (conditionJson == null || conditionJson.isBlank()) {
            log.warn("[UserResolve] 条件用户: 配置为空");
            return java.util.Collections.emptyList();
        }
        try {
            return conditionUserAppService.resolveConditionUser(conditionJson, ctx);
        } catch (Exception e) {
            log.warn("[UserResolve] 条件用户解析失败: err={}", e.getMessage(), e);
            return java.util.Collections.emptyList();
        }
    }

    /**
     * 从 ctx 多个位置尝试提取 condition JSON。
     */
    private String extractConditionJson(UserResolveContext ctx) {
        if (ctx.getVariables() != null) {
            Object v = ctx.getVariables().get("conditionJson");
            if (v != null) return String.valueOf(v);
        }
        if (ctx.getFormData() != null) {
            Object v = ctx.getFormData().get("conditionJson");
            if (v != null) return String.valueOf(v);
        }
        return null;
    }
}
