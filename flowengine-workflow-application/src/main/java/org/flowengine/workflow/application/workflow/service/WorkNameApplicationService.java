package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowWorkNameExpressionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowWorkNameExpressionPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 工作名称应用服务 - 提供工作名称表达式功能
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class WorkNameApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(WorkNameApplicationService.class);

    private final WorkflowWorkNameExpressionMapper workNameExpressionMapper;

    /**
     * 获取工作名称表达式列表
     * @param procId 流程定义ID
     * @return 表达式列表
     */
    public List<Map<String, Object>> getExpressions(String procId) {
        log.info("获取工作名称表达式列表 procId={}", procId);
        List<WorkflowWorkNameExpressionPO> expressions = workNameExpressionMapper.selectByProcId(procId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (WorkflowWorkNameExpressionPO expr : expressions) {
            result.add(convertToMap(expr));
        }
        return result;
    }

    /**
     * 获取工作名称表达式（单个）
     * @param procId 流程定义ID
     * @return 表达式Map
     */
    public Map<String, Object> getWorkNameExpression(String procId) {
        log.info("获取工作名称表达式 procId={}", procId);
        Map<String, Object> result = new HashMap<>();
        result.put("procId", procId);

        // 获取默认表达式
        Map<String, Object> defaultExpr = getDefaultExpression(procId);
        if (defaultExpr != null) {
            result.put("defaultExpression", defaultExpr);
            result.put("expressionText", defaultExpr.get("expressionText"));
            result.put("expressionName", defaultExpr.get("expressionName"));
        }

        // 获取所有表达式
        result.put("expressions", getExpressions(procId));

        // 获取可用变量
        result.put("availableVariables", getAvailableVariables());

        return result;
    }

    /**
     * 获取可用变量列表
     * @return 可用变量列表
     */
    public List<Map<String, Object>> getAvailableVariables() {
        log.info("获取可用变量列表");
        List<Map<String, Object>> variables = new ArrayList<>();

        // 基础变量
        variables.add(createVariable("procName", "流程名称", "流程的显示名称"));
        variables.add(createVariable("procKey", "流程Key", "流程的唯一标识Key"));
        variables.add(createVariable("starter", "发起人", "流程发起人的登录名"));
        variables.add(createVariable("starterName", "发起人姓名", "流程发起人的显示名称"));
        variables.add(createVariable("startTime", "发起时间", "流程发起的日期时间"));
        variables.add(createVariable("startDate", "发起日期", "流程发起的日期"));
        variables.add(createVariable("businessKey", "业务编号", "关联的业务编号"));
        variables.add(createVariable("sn", "流水号", "系统生成的流水号"));
        variables.add(createVariable("urgency", "紧急程度", "流程的紧急程度"));
        variables.add(createVariable("deptName", "发起部门", "发起人所属部门名称"));

        return variables;
    }

    private Map<String, Object> createVariable(String name, String label, String description) {
        Map<String, Object> variable = new HashMap<>();
        variable.put("name", name);
        variable.put("label", label);
        variable.put("description", description);
        variable.put("type", "system");
        return variable;
    }

    /**
     * 预览标题
     * @param expression 表达式文本
     * @param variables 变量值映射
     * @return 生成的标题
     */
    public String previewTitle(String expression, Map<String, String> variables) {
        log.info("预览标题: expression={}, variables={}", expression, variables);

        if (expression == null || expression.isBlank()) {
            return "";
        }

        String result = expression;

        // 替换变量 ${变量名}
        Pattern pattern = Pattern.compile("\\$\\{([^}]+)}");
        Matcher matcher = pattern.matcher(result);

        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            String varName = matcher.group(1);
            String varValue = variables.getOrDefault(varName, "${" + varName + "}");
            matcher.appendReplacement(sb, Matcher.quoteReplacement(varValue));
        }
        matcher.appendTail(sb);
        result = sb.toString();

        // 替换全局变量
        result = result.replace("${procName}", variables.getOrDefault("procName", "测试流程"));
        result = result.replace("${starter}", variables.getOrDefault("starter", "admin"));
        result = result.replace("${starterName}", variables.getOrDefault("starterName", "管理员"));
        result = result.replace("${startTime}", variables.getOrDefault("startTime", java.time.LocalDateTime.now().toString()));
        result = result.replace("${startDate}", variables.getOrDefault("startDate", java.time.LocalDate.now().toString()));
        result = result.replace("${businessKey}", variables.getOrDefault("businessKey", ""));
        result = result.replace("${sn}", variables.getOrDefault("sn", ""));
        result = result.replace("${urgency}", variables.getOrDefault("urgency", "普通"));
        result = result.replace("${deptName}", variables.getOrDefault("deptName", ""));
        result = result.replace("${procKey}", variables.getOrDefault("procKey", ""));

        return result;
    }

    /**
     * 验证表达式
     * @param expression 表达式文本
     * @param expressionType 表达式类型
     * @return 验证结果
     */
    public Map<String, Object> validateExpression(String expression, String expressionType) {
        log.info("验证表达式 expression={}, type={}", expression, expressionType);

        Map<String, Object> result = new HashMap<>();
        result.put("valid", true);
        result.put("expression", expression);
        result.put("expressionType", expressionType);

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        List<String> suggestions = new ArrayList<>();

        if (expression == null || expression.isBlank()) {
            errors.add("表达式不能为空");
            result.put("valid", false);
        } else {
            // 检查变量格式
            Pattern pattern = Pattern.compile("\\$\\{([^}]+)}");
            Matcher matcher = pattern.matcher(expression);
            List<String> foundVars = new ArrayList<>();

            while (matcher.find()) {
                String varName = matcher.group(1);
                foundVars.add(varName);
            }

            result.put("foundVariables", foundVars);

            // 检查是否使用了不存在的变量
            List<String> availableVars = List.of(
                    "procName", "procKey", "starter", "starterName",
                    "startTime", "startDate", "businessKey", "sn",
                    "urgency", "deptName"
            );

            for (String var : foundVars) {
                if (!availableVars.contains(var)) {
                    warnings.add("变量 '" + var + "' 不是系统预置变量，可能无法正确解析");
                }
            }

            // 建议
            if (foundVars.isEmpty()) {
                suggestions.add("建议添加变量以生成动态标题");
            }
            if (!expression.contains("${procName}") && !expression.contains("${starter}")) {
                suggestions.add("建议包含发起人或流程名称以便识别");
            }
        }

        result.put("errors", errors);
        result.put("warnings", warnings);
        result.put("suggestions", suggestions);

        return result;
    }

    /**
     * 保存工作名称表达式
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveWorkNameExpression(Map<String, Object> data) {
        log.info("保存工作名称表达式 {}", data);

        String procId = (String) data.get("procId");
        String expressionText = (String) data.get("expressionText");
        String expressionName = (String) data.get("expressionName");
        Boolean isDefault = data.get("isDefault") != null ? (Boolean) data.get("isDefault") : false;
        Long createUser = data.get("createUser") != null ? ((Number) data.get("createUser")).longValue() : null;

        // 如果设为默认，先取消其他默认
        if (Boolean.TRUE.equals(isDefault)) {
            workNameExpressionMapper.clearDefaultByProcId(procId);
        }

        // 检查是否存在
        if (data.get("id") != null) {
            Long id = ((Number) data.get("id")).longValue();
            WorkflowWorkNameExpressionPO existing = workNameExpressionMapper.selectById(id);
            if (existing != null) {
                workNameExpressionMapper.updateExpression(id, expressionText, expressionName, isDefault);
                return;
            }
        }

        // 新增
        workNameExpressionMapper.insertExpression(procId, expressionText, expressionName, isDefault, createUser);
    }

    /**
     * 保存工作名称表达式（带参数版本）
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveWorkNameExpression(String procId, String expression, String expressionType, String defaultTitle) {
        log.info("保存工作名称表达式 procId={}, expression={}", procId, expression);

        Map<String, Object> data = new HashMap<>();
        data.put("procId", procId);
        data.put("expressionText", expression);
        data.put("expressionName", defaultTitle);
        data.put("isDefault", true);

        saveWorkNameExpression(data);
    }

    /**
     * 批量保存工作名称表达式
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveWorkNameExpressions(List<Map<String, Object>> expressions) {
        log.info("批量保存工作名称表达式 count={}", expressions.size());

        for (Map<String, Object> expr : expressions) {
            saveWorkNameExpression(expr);
        }
    }

    /**
     * 删除工作名称表达式
     * @param id 表达式ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteExpression(Long id) {
        log.info("删除工作名称表达式 id={}", id);
        workNameExpressionMapper.deleteById(id);
    }

    /**
     * 删除工作名称表达式（根据流程ID）
     * @param procId 流程定义ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteWorkNameExpression(String procId) {
        log.info("删除工作名称表达式 procId={}", procId);
        workNameExpressionMapper.deleteByProcId(procId);
    }

    /**
     * 根据流程ID删除所有表达式
     * @param procId 流程定义ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteByProcId(String procId) {
        log.info("删除流程所有工作名称表达式: procId={}", procId);
        workNameExpressionMapper.deleteByProcId(procId);
    }

    /**
     * 获取默认表达式
     * @param procId 流程定义ID
     * @return 默认表达式
     */
    public Map<String, Object> getDefaultExpression(String procId) {
        log.info("获取默认工作名称表达式 procId={}", procId);
        List<WorkflowWorkNameExpressionPO> expressions = workNameExpressionMapper.selectByProcId(procId);
        for (WorkflowWorkNameExpressionPO expr : expressions) {
            if (Boolean.TRUE.equals(expr.getIsDefault())) {
                return convertToMap(expr);
            }
        }
        return null;
    }

    private Map<String, Object> convertToMap(WorkflowWorkNameExpressionPO po) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", po.getId());
        map.put("procId", po.getProcId());
        map.put("expressionText", po.getExpressionText());
        map.put("expressionName", po.getExpressionName());
        map.put("isDefault", po.getIsDefault());
        map.put("createUser", po.getCreateUser());
        map.put("createTime", po.getCreateTime());
        map.put("updateTime", po.getUpdateTime());
        return map;
    }
}
