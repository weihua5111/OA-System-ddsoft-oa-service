package org.flowengine.workflow.application.definition;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.step.dto.ConditionExpressionDTO;
import org.flowengine.workflow.application.step.dto.ConditionExpressionSaveRequest;
import org.flowengine.workflow.infrastructure.workflow.mapper.ConditionExpressionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ConditionExpressionPO;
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

    private final ConditionExpressionMapper conditionExpressionMapper;

    /**
     * 根据流程定义ID获取条件表达式列表
     *
     * @param definitionId 流程定义ID
     * @return 条件表达式DTO列表
     */
    public List<ConditionExpressionDTO> getConditionExpressionList(String definitionId) {
        log.info("查询流程条件表达式: definitionId={}", definitionId);
        List<ConditionExpressionPO> list = conditionExpressionMapper.selectByDefinitionId(definitionId);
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
        List<ConditionExpressionPO> list = conditionExpressionMapper.selectByStepId(stepId);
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
        List<ConditionExpressionPO> list = conditionExpressionMapper.selectBySourceStepId(sourceStepId);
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
        ConditionExpressionPO po = conditionExpressionMapper.selectById(id);
        return convertToDTO(po);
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
        conditionExpressionMapper.deleteByDefinitionId(request.getDefinitionId());

        // 新增新数据
        if (request.getExpressions() != null && !request.getExpressions().isEmpty()) {
            List<ConditionExpressionPO> poList = convertToPOList(request.getDefinitionId(), request.getExpressions(), userId);
            for (ConditionExpressionPO po : poList) {
                conditionExpressionMapper.insert(po);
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
        conditionExpressionMapper.deleteByDefinitionId(definitionId);

        if (expressions != null && !expressions.isEmpty()) {
            List<ConditionExpressionPO> poList = convertToPOList(definitionId, expressions, userId);
            for (ConditionExpressionPO po : poList) {
                conditionExpressionMapper.insert(po);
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
        conditionExpressionMapper.deleteByStepId(stepId);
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
     * 将DTO列表转换为PO列表
     */
    private List<ConditionExpressionPO> convertToPOList(String definitionId, List<ConditionExpressionDTO> expressions, Long userId) {
        List<ConditionExpressionPO> poList = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        String createBy = userId != null ? userId.toString() : "system";

        for (ConditionExpressionDTO dto : expressions) {
            ConditionExpressionPO po = new ConditionExpressionPO();
            po.setDefinitionId(definitionId);
            po.setStepId(dto.getStepId());
            po.setSourceStepId(dto.getSourceStepId());
            po.setTargetStepId(dto.getTargetStepId());
            po.setFlowSequence(dto.getFlowSequence());
            po.setExpressionType(dto.getExpressionType());
            po.setExpressionContent(dto.getExpressionContent());
            po.setExpressionDesc(dto.getExpressionDesc());
            po.setPriority(dto.getPriority());
            po.setIsDefault(dto.getIsDefault());
            po.setCreateBy(createBy);
            po.setCreateTime(now);
            po.setUpdateBy(createBy);
            po.setUpdateTime(now);
            po.setDelFlag(0);
            po.setRemark(dto.getRemark());
            poList.add(po);
        }

        return poList;
    }

    /**
     * 将PO转换为DTO
     */
    private ConditionExpressionDTO convertToDTO(ConditionExpressionPO po) {
        if (po == null) {
            return null;
        }
        ConditionExpressionDTO dto = new ConditionExpressionDTO();
        dto.setId(po.getId());
        dto.setDefinitionId(po.getDefinitionId());
        dto.setStepId(po.getStepId());
        dto.setSourceStepId(po.getSourceStepId());
        dto.setTargetStepId(po.getTargetStepId());
        dto.setFlowSequence(po.getFlowSequence());
        dto.setExpressionType(po.getExpressionType());
        dto.setExpressionContent(po.getExpressionContent());
        dto.setExpressionDesc(po.getExpressionDesc());
        dto.setPriority(po.getPriority());
        dto.setIsDefault(po.getIsDefault());
        dto.setCreateBy(po.getCreateBy());
        dto.setUpdateBy(po.getUpdateBy());
        if (po.getCreateTime() != null) {
            dto.setCreateTime(po.getCreateTime().toString());
        }
        if (po.getUpdateTime() != null) {
            dto.setUpdateTime(po.getUpdateTime().toString());
        }
        dto.setRemark(po.getRemark());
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
