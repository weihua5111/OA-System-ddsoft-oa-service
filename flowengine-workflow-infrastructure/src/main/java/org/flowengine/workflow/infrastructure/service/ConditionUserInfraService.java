package org.flowengine.workflow.infrastructure.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.workflow.domain.model.condition.ConditionConfig;
import org.flowengine.workflow.domain.model.condition.SingleCondition;
import org.flowengine.workflow.domain.model.user.UserResolveContext;
import org.flowengine.workflow.domain.service.ConditionUserDomainService;
import org.flowengine.workflow.domain.service.FormDataFacade;
import org.flowengine.workflow.domain.service.UserResolveDomainService;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 条件用户解析基础设施服务
 * 实现 ConditionUserDomainService 接口
 * 移动自原 domain.service.ConditionUserDomainService。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
public class ConditionUserInfraService implements ConditionUserDomainService {

    private static final Logger log = LoggerFactory.getLogger(ConditionUserInfraService.class);

    private final OpinionMapper opinionMapper;
    private final UserResolveDomainService userResolveDomainService;
    private final FormDataFacade formDataFacade;
    private final ObjectMapper objectMapper;

    public ConditionUserInfraService(OpinionMapper opinionMapper,
                                     UserResolveDomainService userResolveDomainService,
                                     FormDataFacade formDataFacade,
                                     ObjectMapper objectMapper) {
        this.opinionMapper = opinionMapper;
        this.userResolveDomainService = userResolveDomainService;
        this.formDataFacade = formDataFacade;
        this.objectMapper = objectMapper;
    }

    @Override
    public List<String> resolveConditionUser(ConditionConfig config, UserResolveContext ctx) {
        if (config == null || ctx == null) {
            log.warn("条件用户解析失败: 参数为空");
            return Collections.emptyList();
        }

        log.info("条件用户解析: ctx={}", ctx);

        String conditionType = config.conditionType();
        if (conditionType == null || conditionType.isEmpty()) {
            log.warn("条件类型为空");
            return Collections.emptyList();
        }

        String logic = config.logic();
        if (logic == null || logic.isEmpty()) {
            logic = LOGIC_AND;
        }

        List<SingleCondition> conditions = config.conditions();
        if (conditions == null || conditions.isEmpty()) {
            log.warn("条件列表为空");
            return Collections.emptyList();
        }

        List<ConditionResult> results = new ArrayList<>();
        for (SingleCondition condition : conditions) {
            ConditionResult result = evaluateCondition(condition, ctx);
            results.add(result);
        }

        return mergeConditionResults(results, logic, ctx);
    }

    private ConditionResult evaluateCondition(SingleCondition condition, UserResolveContext ctx) {
        String conditionType = condition.conditionType();

        log.debug("评估条件: type={}", conditionType);

        return switch (conditionType) {
            case CONDITION_TYPE_FIELD -> evaluateFieldCondition(condition, ctx);
            case CONDITION_TYPE_STEP_APPROVER -> evaluateStepApproverCondition(condition, ctx);
            case CONDITION_TYPE_USER_ATTR -> evaluateUserAttrCondition(condition, ctx);
            default -> {
                log.warn("未知的条件类型: {}", conditionType);
                yield ConditionResult.fail();
            }
        };
    }

    @Override
    public ConditionResult evaluateFieldCondition(SingleCondition condition, UserResolveContext ctx) {
        String fieldId = condition.fieldId();
        String operator = condition.operator();
        if (operator == null || operator.isEmpty()) {
            operator = OPERATOR_EQ;
        }

        Object fieldValue = getFormFieldValue(fieldId, ctx);

        return evaluateOperator(operator, fieldValue, condition);
    }

    private ConditionResult evaluateOperator(String operator, Object actualValue, SingleCondition condition) {
        Object targetValue = condition.value();
        Object minValue = condition.minValue();
        Object maxValue = condition.maxValue();
        List<Object> values = condition.values();

        boolean result;

        switch (operator.toUpperCase()) {
            case OPERATOR_EQ -> result = equals(actualValue, targetValue);
            case OPERATOR_NE -> result = !equals(actualValue, targetValue);
            case OPERATOR_GT -> result = compare(actualValue, targetValue) > 0;
            case OPERATOR_GE -> result = compare(actualValue, targetValue) >= 0;
            case OPERATOR_LT -> result = compare(actualValue, targetValue) < 0;
            case OPERATOR_LE -> result = compare(actualValue, targetValue) <= 0;
            case OPERATOR_BETWEEN -> result = between(actualValue, minValue, maxValue);
            case OPERATOR_IN -> result = in(actualValue, values);
            case OPERATOR_NOT_IN -> result = !in(actualValue, values);
            case OPERATOR_CONTAINS -> result = contains(actualValue, targetValue);
            case OPERATOR_NOT_CONTAINS -> result = !contains(actualValue, targetValue);
            default -> {
                log.warn("未知的运算符: {}", operator);
                result = false;
            }
        }

        log.debug("条件评估结果: operator={}, actualValue={}, targetValue={}, result={}",
                operator, actualValue, targetValue, result);

        return ConditionResult.of(result);
    }

    private Object getFormFieldValue(String fieldId, UserResolveContext ctx) {
        if (fieldId == null || fieldId.isEmpty()) {
            return null;
        }

        if (ctx.getFormData() != null) {
            return ctx.getFormData().get(fieldId);
        }

        return formDataFacade.getFieldValue(ctx.getInstId(), ctx.getStepId(), fieldId);
    }

    @Override
    public ConditionResult evaluateStepApproverCondition(SingleCondition condition, UserResolveContext ctx) {
        String targetStepId = condition.stepId();
        String targetUserId = condition.userId();
        String operator = condition.operator();
        if (operator == null || operator.isEmpty()) {
            operator = OPERATOR_EQ;
        }

        List<String> stepApprovers = getStepApprovers(targetStepId, ctx.getInstId());

        log.debug("步骤审批人条件: stepId={}, targetUserId={}, approvers={}",
                targetStepId, targetUserId, stepApprovers);

        boolean result;
        if (OPERATOR_EQ.equalsIgnoreCase(operator)) {
            result = stepApprovers.contains(targetUserId);
        } else if (OPERATOR_NE.equalsIgnoreCase(operator)) {
            result = !stepApprovers.contains(targetUserId);
        } else {
            result = false;
        }

        return ConditionResult.of(result);
    }

    private List<String> getStepApprovers(String stepId, String instId) {
        if (instId == null || stepId == null) {
            return Collections.emptyList();
        }

        List<OpinionPO> opinions = opinionMapper.selectByInstIdAndStepId(instId, stepId);
        if (opinions == null || opinions.isEmpty()) {
            return Collections.emptyList();
        }

        return opinions.stream()
                .map(OpinionPO::getUserId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
    }

    @Override
    public ConditionResult evaluateUserAttrCondition(SingleCondition condition, UserResolveContext ctx) {
        String attrName = condition.attrName();
        String operator = condition.operator();
        Object targetValue = condition.value();
        List<Object> values = condition.values();

        Object actualValue = getUserAttrValue(attrName, ctx);

        log.debug("用户属性条件: attrName={}, actualValue={}, targetValue={}",
                attrName, actualValue, targetValue);

        boolean result;
        if (OPERATOR_EQ.equalsIgnoreCase(operator)) {
            result = equals(actualValue, targetValue);
        } else if (OPERATOR_NE.equalsIgnoreCase(operator)) {
            result = !equals(actualValue, targetValue);
        } else if (OPERATOR_IN.equalsIgnoreCase(operator)) {
            result = in(actualValue, values);
        } else if (OPERATOR_NOT_IN.equalsIgnoreCase(operator)) {
            result = !in(actualValue, values);
        } else {
            result = false;
        }

        return ConditionResult.of(result);
    }

    private Object getUserAttrValue(String attrName, UserResolveContext ctx) {
        if (attrName == null || ctx.getCurrentUserId() == null) {
            return null;
        }

        return formDataFacade.getUserAttrValue(ctx.getCurrentUserId(), attrName);
    }

    private List<String> mergeConditionResults(List<ConditionResult> results,
                                               String logic,
                                               UserResolveContext ctx) {
        if (results.isEmpty()) {
            return Collections.emptyList();
        }

        boolean allMatch = results.stream().allMatch(ConditionResult::isMatch);
        boolean anyMatch = results.stream().anyMatch(ConditionResult::isMatch);

        if (LOGIC_AND.equalsIgnoreCase(logic)) {
            if (allMatch) {
                return getAllCandidateUsers(ctx);
            } else {
                return Collections.emptyList();
            }
        } else {
            if (anyMatch) {
                return getAllCandidateUsers(ctx);
            } else {
                return Collections.emptyList();
            }
        }
    }

    private List<String> getAllCandidateUsers(UserResolveContext ctx) {
        List<String> users = new ArrayList<>();

        if (ctx.getUserIds() != null) {
            users.addAll(ctx.getUserIds());
        }

        if (ctx.getDeptIds() != null) {
            for (String deptId : ctx.getDeptIds()) {
                List<String> deptUsers = formDataFacade.getUsersByDeptId(deptId);
                if (deptUsers != null) {
                    users.addAll(deptUsers);
                }
            }
        }

        if (ctx.getRoleIds() != null) {
            for (String roleId : ctx.getRoleIds()) {
                List<String> roleUsers = formDataFacade.getUsersByRoleId(roleId);
                if (roleUsers != null) {
                    users.addAll(roleUsers);
                }
            }
        }

        return users.stream().distinct().collect(Collectors.toList());
    }

    private boolean equals(Object actual, Object target) {
        if (actual == null && target == null) {
            return true;
        }
        if (actual == null || target == null) {
            return false;
        }

        if (isNumeric(actual) && isNumeric(target)) {
            return compare(actual, target) == 0;
        }

        if (isDate(actual) && isDate(target)) {
            LocalDate date1 = parseDate(actual);
            LocalDate date2 = parseDate(target);
            return date1 != null && date2 != null && date1.equals(date2);
        }

        String strActual = String.valueOf(actual);
        String strTarget = String.valueOf(target);
        return strActual.equalsIgnoreCase(strTarget);
    }

    private int compare(Object actual, Object target) {
        if (actual == null || target == null) {
            return 0;
        }

        if (isNumeric(actual) && isNumeric(target)) {
            BigDecimal num1 = toBigDecimal(actual);
            BigDecimal num2 = toBigDecimal(target);
            return num1.compareTo(num2);
        }

        if (isDate(actual) && isDate(target)) {
            LocalDate date1 = parseDate(actual);
            LocalDate date2 = parseDate(target);
            if (date1 != null && date2 != null) {
                return date1.compareTo(date2);
            }
        }

        return String.valueOf(actual).compareTo(String.valueOf(target));
    }

    private boolean between(Object actual, Object min, Object max) {
        if (actual == null || min == null || max == null) {
            return false;
        }

        int compareMin = compare(actual, min);
        int compareMax = compare(actual, max);

        return compareMin >= 0 && compareMax <= 0;
    }

    private boolean in(Object actual, List<Object> values) {
        if (actual == null || values == null || values.isEmpty()) {
            return false;
        }

        for (Object v : values) {
            if (equals(actual, v)) {
                return true;
            }
        }

        return false;
    }

    private boolean contains(Object actual, Object target) {
        if (actual == null || target == null) {
            return false;
        }

        String strActual = String.valueOf(actual);
        String strTarget = String.valueOf(target);

        return strActual.contains(strTarget);
    }

    private boolean isNumeric(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Number) {
            return true;
        }
        try {
            new BigDecimal(String.valueOf(value));
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private boolean isDate(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof LocalDate || value instanceof LocalDateTime) {
            return true;
        }
        String str = String.valueOf(value);
        return str.matches("\\d{4}-\\d{2}-\\d{2}") ||
               str.matches("\\d{4}-\\d{2}-\\d{2}[T ]\\d{2}:\\d{2}:\\d{2}");
    }

    private BigDecimal toBigDecimal(Object value) {
        if (value instanceof BigDecimal) {
            return (BigDecimal) value;
        }
        return new BigDecimal(String.valueOf(value));
    }

    private LocalDate parseDate(Object value) {
        if (value instanceof LocalDate) {
            return (LocalDate) value;
        }
        if (value instanceof LocalDateTime) {
            return ((LocalDateTime) value).toLocalDate();
        }

        String str = String.valueOf(value);
        try {
            if (str.contains("T")) {
                return LocalDateTime.parse(str).toLocalDate();
            }
            return LocalDate.parse(str);
        } catch (DateTimeParseException e) {
            log.warn("日期解析失败: {}", value);
            return null;
        }
    }
}
