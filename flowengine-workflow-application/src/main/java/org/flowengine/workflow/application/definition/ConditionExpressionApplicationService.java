package org.flowengine.workflow.application.definition;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.step.dto.ConditionExpressionDTO;
import org.flowengine.workflow.application.step.dto.ConditionExpressionSaveRequest;
import org.flowengine.workflow.domain.model.definition.ConditionExpression;
import org.flowengine.workflow.domain.repository.ConditionExpressionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 条件表达式应用服务
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class ConditionExpressionApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ConditionExpressionApplicationService.class);

    private final ConditionExpressionRepository conditionExpressionRepository;

    /**
     * 根据流程定义ID获取条件表达式列表
     *
     * @param definitionId 流程定义ID
     * @return 条件表达式DTO列表
     */
    public List<ConditionExpressionDTO> getConditionExpressionList(String definitionId) {
        log.info("查询流程条件表达式: definitionId={}", definitionId);
        List<ConditionExpression> list = conditionExpressionRepository.findByDefinitionId(definitionId);
        return list.stream().map(this::convertToDTO).collect(Collectors.toList());
    }

    /**
     * 根据步骤ID获取条件表达式列表
     *
     * @param stepId 步骤ID
     * @return 条件表达式DTO列表
     */
    public List<ConditionExpressionDTO> listByStepId(String stepId) {
        log.info("根据步骤ID查询条件表达式: stepId={}", stepId);
        List<ConditionExpression> list = conditionExpressionRepository.findByStepId(stepId);
        return list.stream().map(this::convertToDTO).collect(Collectors.toList());
    }

    /**
     * 根据路由步骤ID获取路由条件表达式列表
     *
     * @param sourceStepId 路由步骤ID
     * @return 条件表达式DTO列表
     */
    public List<ConditionExpressionDTO> getRoutingConditions(String sourceStepId) {
        log.info("查询路由条件表达式: sourceStepId={}", sourceStepId);
        List<ConditionExpression> list = conditionExpressionRepository.findBySourceStepId(sourceStepId);
        return list.stream().map(this::convertToDTO).collect(Collectors.toList());
    }

    /**
     * 根据ID获取条件表达式
     *
     * @param id 表达式ID
     * @return 条件表达式DTO
     */
    public ConditionExpressionDTO getById(Long id) {
        log.info("查询条件表达式: id={}", id);
        ConditionExpression conditionExpression = conditionExpressionRepository.findById(id).orElse(null);
        return convertToDTO(conditionExpression);
    }

    /**
     * 保存流程条件表达式（先删除后新增）
     *
     * @param request 保存请求
     * @param userId  用户ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveConditionExpression(ConditionExpressionSaveRequest request, Long userId) {
        log.info("保存流程条件表达式: definitionId={}, count={}",
                request.getDefinitionId(),
                request.getExpressions() != null ? request.getExpressions().size() : 0);

        // 先逻辑删除旧数据
        conditionExpressionRepository.deleteByDefinitionId(request.getDefinitionId());

        // 新增新数据
        if (request.getExpressions() != null && !request.getExpressions().isEmpty()) {
            List<ConditionExpression> list = convertToDomainList(request.getDefinitionId(), request.getExpressions(), userId);
            for (ConditionExpression conditionExpression : list) {
                conditionExpressionRepository.save(conditionExpression);
            }
        }
        log.info("条件表达式保存完成: definitionId={}", request.getDefinitionId());
    }

    /**
     * 批量保存条件表达式
     *
     * @param definitionId 流程定义ID
     * @param expressions  表达式列表
     * @param userId       用户ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void batchSaveConditionExpressions(String definitionId, List<ConditionExpressionDTO> expressions, Long userId) {
        log.info("批量保存条件表达式: definitionId={}, count={}", definitionId, expressions != null ? expressions.size() : 0);

        // 先删除旧数据
        conditionExpressionRepository.deleteByDefinitionId(definitionId);

        if (expressions != null && !expressions.isEmpty()) {
            List<ConditionExpression> list = convertToDomainList(definitionId, expressions, userId);
            for (ConditionExpression conditionExpression : list) {
                conditionExpressionRepository.save(conditionExpression);
            }
        }
    }

    /**
     * 根据步骤ID删除条件表达式
     *
     * @param stepId 步骤ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteByStepId(String stepId) {
        log.info("删除步骤条件表达式: stepId={}", stepId);
        conditionExpressionRepository.deleteByStepId(stepId);
    }

    /**
     * 验证表达式语法
     *
     * @param expression 表达式内容
     * @return 验证结果
     */
    public ValidationResult validateExpression(String expression) {
        log.debug("验证表达式语法: expression={}", expression);

        if (expression == null || expression.trim().isEmpty()) {
            return ValidationResult.fail("表达式内容不能为空");
        }

        // 基本语法验证
        try {
            // 检查括号匹配
            if (!validateBracketMatch(expression)) {
                return ValidationResult.fail("表达式中括号不匹配");
            }

            // 检查运算符使用
            if (!validateOperators(expression)) {
                return ValidationResult.fail("表达式中运算符使用不正确");
            }

            return ValidationResult.success();
        } catch (Exception e) {
            log.error("表达式验证异常: expression={}", expression, e);
            return ValidationResult.fail("表达式语法错误: " + e.getMessage());
        }
    }

    /**
     * 验证括号匹配
     */
    private boolean validateBracketMatch(String expression) {
        int count = 0;
        for (char c : expression.toCharArray()) {
            if (c == '(') {
                count++;
            } else if (c == ')') {
                count--;
            }
            if (count < 0) {
                return false;
            }
        }
        return count == 0;
    }

    /**
     * 验证运算符使用
     */
    private boolean validateOperators(String expression) {
        // 去除空格后检查末尾运算符
        String trimmed = expression.trim();
        if (trimmed.endsWith("+") || trimmed.endsWith("-") || trimmed.endsWith("*") || trimmed.endsWith("/")) {
            return false;
        }
        return true;
    }

    /**
     * 将DTO列表转换为领域模型列表
     */
    private List<ConditionExpression> convertToDomainList(String definitionId, List<ConditionExpressionDTO> expressions, Long userId) {
        List<ConditionExpression> list = new ArrayList<>();
        // 20261013-A0-2 时间戳在应用层取一次、整批复用，与整改前逐字一致；不下沉到适配器
        LocalDateTime now = LocalDateTime.now();
        String createBy = userId != null ? userId.toString() : "system";

        for (ConditionExpressionDTO dto : expressions) {
            ConditionExpression conditionExpression = new ConditionExpression();
            conditionExpression.setDefinitionId(definitionId);
            conditionExpression.setStepId(dto.getStepId());
            conditionExpression.setSourceStepId(dto.getSourceStepId());
            conditionExpression.setTargetStepId(dto.getTargetStepId());
            conditionExpression.setFlowSequence(dto.getFlowSequence());
            conditionExpression.setExpressionType(dto.getExpressionType());
            conditionExpression.setExpressionContent(dto.getExpressionContent());
            conditionExpression.setExpressionDesc(dto.getExpressionDesc());
            conditionExpression.setPriority(dto.getPriority());
            conditionExpression.setIsDefault(dto.getIsDefault());
            conditionExpression.setCreateBy(createBy);
            conditionExpression.setCreateTime(now);
            conditionExpression.setUpdateBy(createBy);
            conditionExpression.setUpdateTime(now);
            conditionExpression.setDelFlag(0);
            conditionExpression.setRemark(dto.getRemark());
            list.add(conditionExpression);
        }

        return list;
    }

    /**
     * 将领域模型转换为DTO
     */
    private ConditionExpressionDTO convertToDTO(ConditionExpression conditionExpression) {
        if (conditionExpression == null) {
            return null;
        }
        ConditionExpressionDTO dto = new ConditionExpressionDTO();
        dto.setId(conditionExpression.getId());
        dto.setDefinitionId(conditionExpression.getDefinitionId());
        dto.setStepId(conditionExpression.getStepId());
        dto.setSourceStepId(conditionExpression.getSourceStepId());
        dto.setTargetStepId(conditionExpression.getTargetStepId());
        dto.setFlowSequence(conditionExpression.getFlowSequence());
        dto.setExpressionType(conditionExpression.getExpressionType());
        dto.setExpressionContent(conditionExpression.getExpressionContent());
        dto.setExpressionDesc(conditionExpression.getExpressionDesc());
        dto.setPriority(conditionExpression.getPriority());
        dto.setIsDefault(conditionExpression.getIsDefault());
        dto.setCreateBy(conditionExpression.getCreateBy());
        dto.setUpdateBy(conditionExpression.getUpdateBy());
        if (conditionExpression.getCreateTime() != null) {
            dto.setCreateTime(conditionExpression.getCreateTime().toString());
        }
        if (conditionExpression.getUpdateTime() != null) {
            dto.setUpdateTime(conditionExpression.getUpdateTime().toString());
        }
        dto.setRemark(conditionExpression.getRemark());
        return dto;
    }

    /**
     * 验证结果
     */
    public static class ValidationResult {
        private final boolean valid;
        private final String message;

        private ValidationResult(boolean valid, String message) {
            this.valid = valid;
            this.message = message;
        }

        public static ValidationResult success() {
            return new ValidationResult(true, null);
        }

        public static ValidationResult fail(String message) {
            return new ValidationResult(false, message);
        }

        public boolean isValid() {
            return valid;
        }

        public String getMessage() {
            return message;
        }
    }
}
