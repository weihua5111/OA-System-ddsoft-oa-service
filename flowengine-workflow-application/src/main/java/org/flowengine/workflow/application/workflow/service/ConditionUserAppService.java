package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.condition.ConditionConfig;
import org.flowengine.workflow.domain.model.condition.SingleCondition;
import org.flowengine.workflow.domain.model.user.UserResolveContext;
import org.flowengine.workflow.domain.gateway.ConditionUserGateway;
import org.flowengine.workflow.domain.service.ConditionUserDomainService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;

/**
 * 条件用户解析应用服务
 * 对应时序系统 ProcessStepUtil.getConditionUser() 逻辑
 * <p>
 * 注意：使用 Jackson 进行 JSON 解析，替换原有的 fastjson2
 *
 * @author ChenWeihua
 */
@Service
@RequiredArgsConstructor
public class ConditionUserAppService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ConditionUserAppService.class);

    private final ConditionUserGateway conditionUserGateway;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public List<String> resolveConditionUser(String conditionJson, UserResolveContext ctx) {
        if (conditionJson == null || conditionJson.isEmpty()) {
            log.warn("条件配置为空");
            return Collections.emptyList();
        }
        try {
            ConditionConfig config = objectMapper.readValue(conditionJson, ConditionConfig.class);
            return conditionUserGateway.resolveConditionUser(config, ctx);
        } catch (Exception e) {
            log.error("解析条件配置失败: {}", e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    @Transactional(readOnly = true)
    public ConditionUserDomainService.ConditionResult evaluateFieldCondition(String condition, UserResolveContext ctx) {
        if (condition == null || condition.isEmpty()) {
            log.warn("条件为空");
            return ConditionUserDomainService.ConditionResult.fail();
        }
        try {
            SingleCondition singleCondition = objectMapper.readValue(condition, SingleCondition.class);
            return conditionUserGateway.evaluateFieldCondition(singleCondition, ctx);
        } catch (Exception e) {
            log.error("解析条件失败: {}", e.getMessage(), e);
            return ConditionUserDomainService.ConditionResult.fail();
        }
    }

    @Transactional(readOnly = true)
    public ConditionUserDomainService.ConditionResult evaluateStepApproverCondition(String condition, UserResolveContext ctx) {
        if (condition == null || condition.isEmpty()) {
            log.warn("条件为空");
            return ConditionUserDomainService.ConditionResult.fail();
        }
        try {
            SingleCondition singleCondition = objectMapper.readValue(condition, SingleCondition.class);
            return conditionUserGateway.evaluateStepApproverCondition(singleCondition, ctx);
        } catch (Exception e) {
            log.error("解析条件失败: {}", e.getMessage(), e);
            return ConditionUserDomainService.ConditionResult.fail();
        }
    }

    @Transactional(readOnly = true)
    public ConditionUserDomainService.ConditionResult evaluateUserAttrCondition(String condition, UserResolveContext ctx) {
        if (condition == null || condition.isEmpty()) {
            log.warn("条件为空");
            return ConditionUserDomainService.ConditionResult.fail();
        }
        try {
            SingleCondition singleCondition = objectMapper.readValue(condition, SingleCondition.class);
            return conditionUserGateway.evaluateUserAttrCondition(singleCondition, ctx);
        } catch (Exception e) {
            log.error("解析条件失败: {}", e.getMessage(), e);
            return ConditionUserDomainService.ConditionResult.fail();
        }
    }
}
