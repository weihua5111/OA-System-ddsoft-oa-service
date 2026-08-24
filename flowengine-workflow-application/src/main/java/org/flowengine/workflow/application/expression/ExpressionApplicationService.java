package org.flowengine.workflow.application.expression;

import org.flowengine.workflow.application.expression.dto.ExpressionPreviewRequest;
import org.flowengine.workflow.application.expression.dto.ExpressionPreviewResponse;
import org.flowengine.workflow.application.expression.dto.ExpressionTemplateDTO;
import org.flowengine.workflow.application.expression.dto.ExpressionVariableDTO;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 表达式应用服务
 */
@Service
public class ExpressionApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ExpressionApplicationService.class);

    private static final Pattern SIMPLE_VAR_PATTERN = Pattern.compile("^\\$\\{\\s*([a-zA-Z0-9_.$-]+)\\s*}$");

    /**
     * 获取表达式变量列表
     */
    public List<ExpressionVariableDTO> getExpressionVariables(String definitionId) {
        List<ExpressionVariableDTO> variables = new ArrayList<>();

        // 系统变量
        variables.add(createVariable("currentUserId", "当前用户ID", "STRING", "系统变量"));
        variables.add(createVariable("currentUserName", "当前用户名称", "STRING", "系统变量"));
        variables.add(createVariable("currentDeptId", "当前部门ID", "STRING", "系统变量"));
        variables.add(createVariable("currentTime", "当前时间", "DATETIME", "系统变量"));
        variables.add(createVariable("procId", "流程定义ID", "STRING", "系统变量"));
        variables.add(createVariable("instId", "流程实例ID", "STRING", "系统变量"));

        return variables;
    }

    /**
     * 获取表达式模板列表
     */
    public List<ExpressionTemplateDTO> getExpressionTemplates() {
        List<ExpressionTemplateDTO> templates = new ArrayList<>();

        templates.add(createTemplate("concat", "字符串拼接", "${concat(a, b)}"));
        templates.add(createTemplate("if", "条件判断", "${if(condition, trueValue, falseValue)}"));
        templates.add(createTemplate("dateFormat", "日期格式化", "${dateFormat(date, format)}"));
        templates.add(createTemplate("seq", "序列号", "${seq(prefix, length)}"));

        return templates;
    }

    /**
     * 预览表达式结果
     */
    public ExpressionPreviewResponse previewExpression(ExpressionPreviewRequest request) {
        ExpressionPreviewResponse response = new ExpressionPreviewResponse();
        try {
            if (request == null || request.getExpression() == null || request.getExpression().isBlank()) {
                response.setSuccess(false);
                response.setErrorMessage("表达式不能为空");
                return response;
            }

            Map<String, Object> context = buildContext(request.getFormData());
            String result = evaluateExpression(request.getExpression().trim(), context);

            response.setSuccess(true);
            response.setResult(result);
            response.setVariables(context);
        } catch (Exception e) {
            log.warn("表达式预览失败: {}", e.getMessage(), e);
            response.setSuccess(false);
            response.setErrorMessage(e.getMessage());
        }
        return response;
    }

    private Map<String, Object> buildContext(Map<String, Object> formData) {
        Map<String, Object> context = new HashMap<>();
        if (formData != null) {
            context.putAll(formData);
        }

        // 这里显式补充系统变量，确保“变量预览”不是静态占位文本，避免假可用。
        context.putIfAbsent("currentUserId", "preview-user");
        context.putIfAbsent("currentUserName", "预览用户");
        context.putIfAbsent("currentDeptId", "preview-dept");
        context.putIfAbsent("currentTime", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        context.putIfAbsent("procId", "preview-proc");
        context.putIfAbsent("instId", "preview-inst");
        return context;
    }

    private String evaluateExpression(String expression, Map<String, Object> context) {
        Matcher matcher = SIMPLE_VAR_PATTERN.matcher(expression);
        if (matcher.matches()) {
            Object value = context.get(matcher.group(1));
            return value == null ? "" : String.valueOf(value);
        }

        if (expression.startsWith("${concat(") && expression.endsWith(")}")) {
            String[] args = extractArgs(expression, "concat");
            String left = resolveArg(args, 0, context);
            String right = resolveArg(args, 1, context);
            return left + right;
        }

        if (expression.startsWith("${if(") && expression.endsWith(")}")) {
            String[] args = extractArgs(expression, "if");
            String condition = resolveArg(args, 0, context);
            boolean pass = "true".equalsIgnoreCase(condition) || "1".equals(condition);
            return pass ? resolveArg(args, 1, context) : resolveArg(args, 2, context);
        }

        if (expression.startsWith("${dateFormat(") && expression.endsWith(")}")) {
            String[] args = extractArgs(expression, "dateFormat");
            String dateValue = resolveArg(args, 0, context);
            String pattern = resolveArg(args, 1, context);
            if (pattern == null || pattern.isBlank()) {
                pattern = "yyyy-MM-dd";
            }
            LocalDateTime dt = parseDateTime(dateValue);
            return dt.format(DateTimeFormatter.ofPattern(pattern));
        }

        if (expression.startsWith("${seq(") && expression.endsWith(")}")) {
            String[] args = extractArgs(expression, "seq");
            String prefix = resolveArg(args, 0, context);
            int length = parseInt(resolveArg(args, 1, context), 6);
            String raw = UUID.randomUUID().toString().replace("-", "");
            String seq = raw.substring(0, Math.max(1, Math.min(length, raw.length()))).toUpperCase();
            return (prefix == null ? "" : prefix) + seq;
        }

        throw new IllegalArgumentException("暂不支持的表达式格式");
    }

    private String[] extractArgs(String expression, String fn) {
        String body = expression.substring(("${" + fn + "(").length(), expression.length() - 2);
        return body.split("\\s*,\\s*");
    }

    private String resolveArg(String[] args, int index, Map<String, Object> context) {
        if (index >= args.length) {
            return "";
        }
        String arg = args[index] == null ? "" : args[index].trim();
        if ((arg.startsWith("\"") && arg.endsWith("\"")) || (arg.startsWith("'") && arg.endsWith("'"))) {
            return arg.substring(1, arg.length() - 1);
        }
        Object value = context.get(arg);
        return value == null ? arg : String.valueOf(value);
    }

    private LocalDateTime parseDateTime(String value) {
        if (value == null || value.isBlank()) {
            return LocalDateTime.now();
        }
        try {
            return LocalDateTime.parse(value, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (Exception ignore) {
            return LocalDateTime.now();
        }
    }

    private int parseInt(String value, int defaultVal) {
        try {
            return Integer.parseInt(value);
        } catch (Exception ignore) {
            return defaultVal;
        }
    }

    private ExpressionVariableDTO createVariable(String code, String name, String type, String category) {
        ExpressionVariableDTO dto = new ExpressionVariableDTO();
        dto.setCode(code);
        dto.setName(name);
        dto.setType(type);
        dto.setCategory(category);
        return dto;
    }

    private ExpressionTemplateDTO createTemplate(String code, String name, String expression) {
        ExpressionTemplateDTO dto = new ExpressionTemplateDTO();
        dto.setCode(code);
        dto.setName(name);
        dto.setExpression(expression);
        return dto;
    }
}
