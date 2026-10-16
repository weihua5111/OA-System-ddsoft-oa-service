package org.flowengine.workflow.application.workflow.service;

import cn.hutool.core.convert.Convert;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.application.workflow.dto.TimingSubmitRuleRequest;
import org.flowengine.workflow.application.workflow.dto.TimingSubmitRuleResponse;
import org.flowengine.workflow.domain.model.definition.TimingSubmitRule;
import org.flowengine.workflow.domain.repository.TimingSubmitRuleRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * 定时提交规则配置应用服务
 * 提供流程模型定时提交规则的保存、查询、删除等业务逻辑
 *
 * @author 陈伟华 Developer
 * @since 2026-07-14
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TimingSubmitRuleApplicationService {

    private final TimingSubmitRuleRepository timingSubmitRuleRepository;
    private final ObjectMapper objectMapper;

    /**
     * 根据流程定义ID + 版本号获取定时提交规则配置
     *
     * @param definitionId 流程定义ID
     * @param procVersion 流程定义版本号
     * @return 定时提交规则配置响应
     */
    public TimingSubmitRuleResponse getByDefinitionId(String definitionId, Integer procVersion) {
        validateProcVersion(procVersion);
        log.info("查询定时提交规则配置: definitionId={}, procVersion={}", definitionId, procVersion);

        TimingSubmitRule rule = timingSubmitRuleRepository.findByDefinitionId(definitionId, procVersion).orElse(null);

        if (rule == null) {
            // 返回空的配置
            return new TimingSubmitRuleResponse(
                    null, definitionId, procVersion, 0,
                    Collections.emptyList(), Collections.emptyList(),
                    null, null, null, null
            );
        }

        return convertToResponse(rule);
    }

    /**
     * 保存或更新定时提交规则配置
     * 如果该版本已存在则更新，不存在则新增
     *
     * @param request 定时提交规则配置请求
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveOrUpdate(TimingSubmitRuleRequest request) {
        Integer procVersion = request.getProcVersion();
        validateProcVersion(procVersion);
        log.info("保存定时提交规则配置: definitionId={}, procVersion={}, enabled={}",
                request.getDefinitionId(), procVersion, request.getEnabled());

        // 1. 查询该版本是否已存在
        TimingSubmitRule existing = timingSubmitRuleRepository
                .findByDefinitionId(request.getDefinitionId(), procVersion).orElse(null);

        // 2. 转换为JSON
        String rulesJson = null;
        String stepDefaultsJson = null;

        try {
            if (request.getRules() != null && !request.getRules().isEmpty()) {
                rulesJson = objectMapper.writeValueAsString(request.getRules());
            }
            if (request.getStepDefaults() != null && !request.getStepDefaults().isEmpty()) {
                stepDefaultsJson = objectMapper.writeValueAsString(request.getStepDefaults());
            }
        } catch (JsonProcessingException e) {
            log.error("序列化JSON失败", e);
            throw new RuntimeException("序列化规则配置失败: " + e.getMessage());
        }

        // 3. 保存或更新
        if (existing != null) {
            // 更新
            existing.setEnabled(request.getEnabled() != null ? request.getEnabled() : 0);
            existing.setRulesJson(rulesJson);
            existing.setStepDefaultsJson(stepDefaultsJson);
            existing.setUpdateBy(SecurityUtils.getUsername());
            existing.setUpdateTime(LocalDateTime.now());
            timingSubmitRuleRepository.update(existing);
            log.info("更新定时提交规则配置成功: id={}, procVersion={}", existing.getId(), procVersion);
        } else {
            // 新增
            TimingSubmitRule newRule = new TimingSubmitRule();
            newRule.setId(UUID.randomUUID().toString().replace("-", ""));
            newRule.setDefinitionId(request.getDefinitionId());
            newRule.setProcVersion(procVersion);
            newRule.setEnabled(request.getEnabled() != null ? request.getEnabled() : 0);
            newRule.setRulesJson(rulesJson);
            newRule.setStepDefaultsJson(stepDefaultsJson);
            newRule.setCreateBy(SecurityUtils.getUsername());
            newRule.setCreateTime(LocalDateTime.now());
            newRule.setUpdateBy(SecurityUtils.getUsername());
            newRule.setUpdateTime(LocalDateTime.now());
            newRule.setTenantId(Convert.toLong(LoginHelper.getTenantId()));
            newRule.setDelFlag(0);
            timingSubmitRuleRepository.save(newRule);
            log.info("新增定时提交规则配置成功: id={}", newRule.getId());
        }
    }

    /**
     * 删除定时提交规则配置（逻辑删除）
     *
     * @param definitionId 流程定义ID
     * @param procVersion 流程定义版本号
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteByDefinitionId(String definitionId, Integer procVersion) {
        validateProcVersion(procVersion);
        log.info("删除定时提交规则配置: definitionId={}, procVersion={}", definitionId, procVersion);

        int rows = timingSubmitRuleRepository.deleteByDefinitionId(definitionId, procVersion);

        log.info("删除定时提交规则配置完成: definitionId={}, procVersion={}, 影响行数={}",
                definitionId, procVersion, rows);
    }

    /**
     * 切换启用状态
     *
     * @param definitionId 流程定义ID
     * @param procVersion 流程定义版本号
     * @param enabled 是否启用 (0-禁用, 1-启用)
     */
    @Transactional(rollbackFor = Exception.class)
    public void toggleEnabled(String definitionId, Integer procVersion, Integer enabled) {
        validateProcVersion(procVersion);
        log.info("切换定时提交状态: definitionId={}, procVersion={}, enabled={}", definitionId, procVersion, enabled);

        TimingSubmitRule rule = timingSubmitRuleRepository.findByDefinitionId(definitionId, procVersion).orElse(null);

        if (rule == null) {
            log.warn("定时提交规则配置不存在: definitionId={}, procVersion={}", definitionId, procVersion);
            return;
        }

        rule.setEnabled(enabled != null ? enabled : 0);
        rule.setUpdateBy(SecurityUtils.getUsername());
        rule.setUpdateTime(LocalDateTime.now());
        timingSubmitRuleRepository.update(rule);

        log.info("切换定时提交状态成功: definitionId={}, procVersion={}, enabled={}", definitionId, procVersion, enabled);
    }

    /**
     * 查询所有已启用的定时规则配置
     * 用于调度器扫描可执行的定时规则
     *
     * @return 已启用的定时规则配置列表
     */
    public List<TimingSubmitRule> getAllEnabledRules() {
        return timingSubmitRuleRepository.findAllEnabled();
    }

    /**
     * 将领域模型转换为响应DTO
     */
    private TimingSubmitRuleResponse convertToResponse(TimingSubmitRule rule) {
        List<TimingSubmitRuleResponse.TimingRuleDTO> rules = new ArrayList<>();
        List<TimingSubmitRuleResponse.StepDefaultDTO> stepDefaults = new ArrayList<>();

        try {
            if (rule.getRulesJson() != null && !rule.getRulesJson().isEmpty()) {
                rules = objectMapper.readValue(rule.getRulesJson(),
                        new TypeReference<List<TimingSubmitRuleResponse.TimingRuleDTO>>() {});
            }
            if (rule.getStepDefaultsJson() != null && !rule.getStepDefaultsJson().isEmpty()) {
                stepDefaults = objectMapper.readValue(rule.getStepDefaultsJson(),
                        new TypeReference<List<TimingSubmitRuleResponse.StepDefaultDTO>>() {});
            }
        } catch (JsonProcessingException e) {
            log.error("解析JSON失败", e);
        }

        return new TimingSubmitRuleResponse(
                rule.getId(),
                rule.getDefinitionId(),
                rule.getProcVersion(),
                rule.getEnabled(),
                rules,
                stepDefaults,
                rule.getCreateBy(),
                rule.getCreateTime(),
                rule.getUpdateBy(),
                rule.getUpdateTime()
        );
    }

    /**
     * 校验流程版本号
     * 定时提交配置按 (definitionId, procVersion) 唯一定位，版本号缺失或非正数都视为非法入参
     *
     * @param procVersion 流程定义版本号
     * @throws WorkflowBusinessException procVersion 为空或小于 1
     */
    private void validateProcVersion(Integer procVersion) {
        if (procVersion == null) {
            throw new WorkflowBusinessException(400, "流程版本号不能为空");
        }
        if (procVersion < 1) {
            throw new WorkflowBusinessException(400, "流程版本号必须大于等于1: " + procVersion);
        }
    }
}
