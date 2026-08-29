package org.flowengine.workflow.application.workflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import cn.hutool.core.convert.Convert;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.infrastructure.workflow.mapper.TimingSubmitRuleMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.TimingSubmitRulePO;
import org.flowengine.workflow.application.workflow.dto.TimingSubmitRuleRequest;
import org.flowengine.workflow.application.workflow.dto.TimingSubmitRuleResponse;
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

    private final TimingSubmitRuleMapper timingSubmitRuleMapper;
    private final ObjectMapper objectMapper;

    /**
     * 根据流程定义ID获取定时提交规则配置
     *
     * @param definitionId 流程定义ID
     * @return 定时提交规则配置响应
     */
    public TimingSubmitRuleResponse getByDefinitionId(String definitionId) {
        log.info("查询定时提交规则配置: definitionId={}", definitionId);

        TimingSubmitRulePO po = timingSubmitRuleMapper.selectOne(
                new LambdaQueryWrapper<TimingSubmitRulePO>()
                        .eq(TimingSubmitRulePO::getDefinitionId, definitionId)
                        .eq(TimingSubmitRulePO::getDelFlag, 0)
        );

        if (po == null) {
            // 返回空的配置
            return new TimingSubmitRuleResponse(
                    null, definitionId, 0,
                    Collections.emptyList(), Collections.emptyList(),
                    null, null, null, null
            );
        }

        return convertToResponse(po);
    }

    /**
     * 保存或更新定时提交规则配置
     * 如果已存在则更新，不存在则新增
     *
     * @param request 定时提交规则配置请求
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveOrUpdate(TimingSubmitRuleRequest request) {
        log.info("保存定时提交规则配置: definitionId={}, enabled={}", request.getDefinitionId(), request.getEnabled());

        // 1. 查询是否已存在
        TimingSubmitRulePO existingPO = timingSubmitRuleMapper.selectOne(
                new LambdaQueryWrapper<TimingSubmitRulePO>()
                        .eq(TimingSubmitRulePO::getDefinitionId, request.getDefinitionId())
                        .eq(TimingSubmitRulePO::getDelFlag, 0)
        );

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
        if (existingPO != null) {
            // 更新
            existingPO.setEnabled(request.getEnabled() != null ? request.getEnabled() : 0);
            existingPO.setRulesJson(rulesJson);
            existingPO.setStepDefaultsJson(stepDefaultsJson);
            existingPO.setUpdateBy(SecurityUtils.getUsername());
            existingPO.setUpdateTime(LocalDateTime.now());
            timingSubmitRuleMapper.updateById(existingPO);
            log.info("更新定时提交规则配置成功: id={}", existingPO.getId());
        } else {
            // 新增
            TimingSubmitRulePO newPO = new TimingSubmitRulePO();
            newPO.setId(UUID.randomUUID().toString().replace("-", ""));
            newPO.setDefinitionId(request.getDefinitionId());
            newPO.setEnabled(request.getEnabled() != null ? request.getEnabled() : 0);
            newPO.setRulesJson(rulesJson);
            newPO.setStepDefaultsJson(stepDefaultsJson);
            newPO.setCreateBy(SecurityUtils.getUsername());
            newPO.setCreateTime(LocalDateTime.now());
            newPO.setUpdateBy(SecurityUtils.getUsername());
            newPO.setUpdateTime(LocalDateTime.now());
            newPO.setTenantId(Convert.toLong(LoginHelper.getTenantId()));
            newPO.setDelFlag(0);
            timingSubmitRuleMapper.insert(newPO);
            log.info("新增定时提交规则配置成功: id={}", newPO.getId());
        }
    }

    /**
     * 删除定时提交规则配置（逻辑删除）
     *
     * @param definitionId 流程定义ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteByDefinitionId(String definitionId) {
        log.info("删除定时提交规则配置: definitionId={}", definitionId);

        int rows = timingSubmitRuleMapper.deleteByDefinitionId(definitionId);

        log.info("删除定时提交规则配置完成: definitionId={}, 影响行数={}", definitionId, rows);
    }

    /**
     * 切换启用状态
     *
     * @param definitionId 流程定义ID
     * @param enabled 是否启用 (0-禁用, 1-启用)
     */
    @Transactional(rollbackFor = Exception.class)
    public void toggleEnabled(String definitionId, Integer enabled) {
        log.info("切换定时提交状态: definitionId={}, enabled={}", definitionId, enabled);

        TimingSubmitRulePO po = timingSubmitRuleMapper.selectOne(
                new LambdaQueryWrapper<TimingSubmitRulePO>()
                        .eq(TimingSubmitRulePO::getDefinitionId, definitionId)
                        .eq(TimingSubmitRulePO::getDelFlag, 0)
        );

        if (po == null) {
            log.warn("定时提交规则配置不存在: definitionId={}", definitionId);
            return;
        }

        po.setEnabled(enabled != null ? enabled : 0);
        po.setUpdateBy(SecurityUtils.getUsername());
        po.setUpdateTime(LocalDateTime.now());
        timingSubmitRuleMapper.updateById(po);

        log.info("切换定时提交状态成功: definitionId={}, enabled={}", definitionId, enabled);
    }

    /**
     * 查询所有已启用的定时规则配置
     * 用于调度器扫描可执行的定时规则
     *
     * @return 已启用的定时规则配置列表
     */
    public List<TimingSubmitRulePO> getAllEnabledRules() {
        return timingSubmitRuleMapper.selectList(
                new LambdaQueryWrapper<TimingSubmitRulePO>()
                        .eq(TimingSubmitRulePO::getEnabled, 1)
                        .eq(TimingSubmitRulePO::getDelFlag, 0)
        );
    }

    /**
     * 将PO转换为响应DTO
     */
    private TimingSubmitRuleResponse convertToResponse(TimingSubmitRulePO po) {
        List<TimingSubmitRuleResponse.TimingRuleDTO> rules = new ArrayList<>();
        List<TimingSubmitRuleResponse.StepDefaultDTO> stepDefaults = new ArrayList<>();

        try {
            if (po.getRulesJson() != null && !po.getRulesJson().isEmpty()) {
                rules = objectMapper.readValue(po.getRulesJson(),
                        new TypeReference<List<TimingSubmitRuleResponse.TimingRuleDTO>>() {});
            }
            if (po.getStepDefaultsJson() != null && !po.getStepDefaultsJson().isEmpty()) {
                stepDefaults = objectMapper.readValue(po.getStepDefaultsJson(),
                        new TypeReference<List<TimingSubmitRuleResponse.StepDefaultDTO>>() {});
            }
        } catch (JsonProcessingException e) {
            log.error("解析JSON失败", e);
        }

        return new TimingSubmitRuleResponse(
                po.getId(),
                po.getDefinitionId(),
                po.getEnabled(),
                rules,
                stepDefaults,
                po.getCreateBy(),
                po.getCreateTime(),
                po.getUpdateBy(),
                po.getUpdateTime()
        );
    }
}
