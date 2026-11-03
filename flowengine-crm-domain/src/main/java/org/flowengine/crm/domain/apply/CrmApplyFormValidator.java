package org.flowengine.crm.domain.apply;

import org.flowengine.crm.domain.enums.ApprovalBizTypeEnum;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

/**
 * 办公申请单表单校验器（BP-03）。
 *
 * <p>20261103-chenweihua：此前审批单对 form_data 是**完全透传、零校验** ——
 * 前端传什么就存什么，字段缺失、取值非法、起止时间倒置都不会有人管。
 * 审批单是审批人做决定的依据，脏数据会直接变成「审批人看着一张空表做决定」。
 *
 * <p><b>为什么放在 domain 层</b>：这五条申请单各有各的字段与取值口径
 * （请假类型有五种假别、借款金额必须大于零、请假时间起止不能倒置…），
 * 是业务规则而不是接口规则；放在应用层会让应用层长出一堆 if 分支，
 * 放在基础设施层又违反分层。
 *
 * <p><b>键名与前端 approval-fields.ts 一一对应</b>：
 * leaveType / leaveDays / leaveReason / leaveTime / travelDays / travelReason /
 * travelAddress / travelBudget / travelTime / loanType / loanAmount / loanReason /
 * urgency / instructContent / visitCustomer / visitReason / visitTime / approvers。
 *
 * <p><b>不抛异常</b>：domain 层只描述事实，错误清单由应用层转成异常。
 */
public final class CrmApplyFormValidator {

    private CrmApplyFormValidator() {
    }

    /** 请假类型：与前端 CRM_LEAVE_TYPE_OPTIONS 同一套取值 */
    private static final List<String> LEAVE_TYPES = List.of("事假", "病假", "产假", "年假", "调休假");

    /** 借款类型：与前端 CRM_LOAN_TYPE_OPTIONS 同一套取值 */
    private static final List<String> LOAN_TYPES = List.of("个人借款", "差旅借款", "采购借款", "备用金");

    /** 紧急状态：与前端 CRM_URGENCY_OPTIONS 同一套取值 */
    private static final List<String> URGENCY_VALUES = List.of("一般", "紧急", "非常紧急");

    /** 字段长度上限（与数据库列宽一致） */
    private static final int REASON_MAX = 300;
    private static final int ADDRESS_MAX = 200;
    private static final int CUSTOMER_MAX = 200;

    /**
     * 校验一张申请单的表单。
     *
     * @param bizType 业务类型（决定用哪套规则）
     * @param formData 表单内容
     * @return 校验结果：字段 + 错误清单
     */
    public static CrmApplyValidationResult validate(String bizType, Map<String, Object> formData) {
        CrmApplyValidationResult result = new CrmApplyValidationResult();
        Map<String, Object> data = formData == null ? Map.of() : formData;
        ApprovalBizTypeEnum type = ApprovalBizTypeEnum.ofCode(bizType);
        if (type == null) {
            result.addError("业务类型取值非法：" + bizType);
            return result;
        }
        switch (type) {
            case LEAVE -> validateLeave(data, result);
            case TRAVEL -> validateTravel(data, result);
            case LOAN -> validateLoan(data, result);
            case REQUEST -> validateInstruct(data, result);
            case VISIT -> validateVisit(data, result);
            default -> {
                // 20261103-chenweihua：订单 / 回款 / 退款 / 报销不是办公申请单，
                // 它们走各自的业务表，这里不碰申请单专有列。
                result.setFields(CrmApplyFieldSet.empty());
            }
        }
        return result;
    }

    /** 请假单：请假类型必填且取值合法，天数大于零，起止时间不倒置 */
    private static void validateLeave(Map<String, Object> data, CrmApplyValidationResult result) {
        CrmApplyFieldSet fields = new CrmApplyFieldSet().setBizType(ApprovalBizTypeEnum.LEAVE.getCode());
        fields.setLeaveType(requireEnum(data, "leaveType", "请假类型", LEAVE_TYPES, result));
        fields.setLeaveDays(readPositiveNumber(data, "leaveDays", "请假天数", result));
        fields.setLeaveReason(readText(data, "leaveReason", "请假原因", REASON_MAX, result));
        readRange(data, fields, "请假时间", result);
        requireApprovers(data, result);
        result.setFields(fields);
    }

    /** 出差单：天数大于零，预算大于零，起止时间不倒置 */
    private static void validateTravel(Map<String, Object> data, CrmApplyValidationResult result) {
        CrmApplyFieldSet fields = new CrmApplyFieldSet().setBizType(ApprovalBizTypeEnum.TRAVEL.getCode());
        fields.setTravelDays(readPositiveNumber(data, "travelDays", "出差天数", result));
        fields.setTravelReason(readText(data, "travelReason", "出差原因", REASON_MAX, result));
        fields.setTravelAddress(readText(data, "travelAddress", "出差地址", ADDRESS_MAX, result));
        fields.setTravelBudget(readPositiveNumber(data, "travelBudget", "费用预算", result));
        readRange(data, fields, "出差时间", result);
        requireApprovers(data, result);
        result.setFields(fields);
    }

    /** 借款单：金额必填且大于零，借款类型必填且取值合法 */
    private static void validateLoan(Map<String, Object> data, CrmApplyValidationResult result) {
        CrmApplyFieldSet fields = new CrmApplyFieldSet().setBizType(ApprovalBizTypeEnum.LOAN.getCode());
        fields.setLoanAmount(readRequiredNumber(data, "loanAmount", "借款金额", result));
        fields.setLoanType(requireEnum(data, "loanType", "借款类型", LOAN_TYPES, result));
        fields.setLoanReason(readText(data, "loanReason", "借款原因", REASON_MAX, result));
        fields.setUrgency(readEnum(data, "urgency", "紧急状态", URGENCY_VALUES, result));
        requireApprovers(data, result);
        result.setFields(fields);
    }

    /** 请示单（biz_type = request）：紧急状态必填且取值合法 */
    private static void validateInstruct(Map<String, Object> data, CrmApplyValidationResult result) {
        CrmApplyFieldSet fields = new CrmApplyFieldSet().setBizType(ApprovalBizTypeEnum.REQUEST.getCode());
        fields.setUrgency(requireEnum(data, "urgency", "紧急状态", URGENCY_VALUES, result));
        fields.setInstructContent(readText(data, "instructContent", "请示内容", REASON_MAX, result));
        requireApprovers(data, result);
        result.setFields(fields);
    }

    /** 拜访单：拜访客户必填，拜访时间格式合法 */
    private static void validateVisit(Map<String, Object> data, CrmApplyValidationResult result) {
        CrmApplyFieldSet fields = new CrmApplyFieldSet().setBizType(ApprovalBizTypeEnum.VISIT.getCode());
        fields.setVisitCustomer(readRequiredText(data, "visitCustomer", "拜访客户", CUSTOMER_MAX, result));
        fields.setVisitReason(readText(data, "visitReason", "拜访事由", REASON_MAX, result));
        LocalDateTime visitTime = parseDateTime(data.get("visitTime"));
        if (data.get("visitTime") != null && visitTime == null) {
            result.addError("拜访时间格式不正确");
        }
        fields.setVisitTime(visitTime);
        requireApprovers(data, result);
        result.setFields(fields);
    }

    /** 审批人员必填：没有审批人，这张单提交上去没人会处理 */
    private static void requireApprovers(Map<String, Object> data, CrmApplyValidationResult result) {
        Object raw = data.get("approvers");
        boolean empty = raw == null
                || (raw instanceof List<?> list && list.isEmpty())
                || (raw instanceof String text && text.isBlank());
        if (empty) {
            result.addError("审批人员不能为空");
        }
    }

    /**
     * 读取起止时间。
     *
     * <p>20261103-chenweihua：起止时间有两个来源 ——
     * 列表列读的是 startTime / endTime，表单控件存的是 leaveTime / travelTime 这样一个区间键。
     * 两个都认，认不出就报「格式不正确」，不猜。
     */
    private static void readRange(Map<String, Object> data, CrmApplyFieldSet fields, String label,
                                   CrmApplyValidationResult result) {
        Object startRaw = data.get("startTime");
        Object endRaw = data.get("endTime");
        if (startRaw == null || endRaw == null) {
            Object[] pair = readRangePair(data);
            if (pair != null) {
                startRaw = pair[0];
                endRaw = pair[1];
            }
        }
        if (startRaw == null && endRaw == null) {
            return;
        }
        LocalDateTime start = parseDateTime(startRaw);
        LocalDateTime end = parseDateTime(endRaw);
        if (startRaw != null && start == null) {
            result.addError(label + "的开始时间格式不正确");
        }
        if (endRaw != null && end == null) {
            result.addError(label + "的结束时间格式不正确");
        }
        if (start != null && end != null && end.isBefore(start)) {
            result.addError(label + "的结束时间不能早于开始时间");
        }
        fields.setStartTime(start);
        fields.setEndTime(end);
    }

    /** 读取 leaveTime / travelTime 这样的区间键（两元素数组） */
    private static Object[] readRangePair(Map<String, Object> data) {
        for (String key : List.of("leaveTime", "travelTime")) {
            Object raw = data.get(key);
            if (raw instanceof List<?> list && list.size() == 2) {
                return new Object[]{list.get(0), list.get(1)};
            }
        }
        return null;
    }

    /** 必填文本：缺了或超长都报错 */
    private static String readRequiredText(Map<String, Object> data, String key, String label, int maxLength,
                                           CrmApplyValidationResult result) {
        String value = readText(data, key, label, maxLength, result);
        if (value == null || value.isEmpty()) {
            result.addError(label + "不能为空");
        }
        return value;
    }

    /** 读文本：超长报错（返回 null 表示没填） */
    private static String readText(Map<String, Object> data, String key, String label, int maxLength,
                                   CrmApplyValidationResult result) {
        Object raw = data.get(key);
        if (raw == null) {
            return null;
        }
        String value = String.valueOf(raw).trim();
        if (value.isEmpty()) {
            return "";
        }
        if (value.length() > maxLength) {
            result.addError(label + "长度不能超过 " + maxLength + " 个字");
            return value.substring(0, maxLength);
        }
        return value;
    }

    /** 必填枚举：缺了或取值不在集合里都报错 */
    private static String requireEnum(Map<String, Object> data, String key, String label, List<String> allowed,
                                      CrmApplyValidationResult result) {
        String value = readEnum(data, key, label, allowed, result);
        if (value == null || value.isEmpty()) {
            result.addError(label + "不能为空");
            return null;
        }
        return value;
    }

    /** 选填枚举：填了才校验取值 */
    private static String readEnum(Map<String, Object> data, String key, String label, List<String> allowed,
                                   CrmApplyValidationResult result) {
        Object raw = data.get(key);
        if (raw == null) {
            return null;
        }
        String value = String.valueOf(raw).trim();
        if (value.isEmpty()) {
            return "";
        }
        if (!allowed.contains(value)) {
            result.addError(label + "取值非法，只能是 " + String.join(" / ", allowed));
            return value;
        }
        return value;
    }

    /** 必填数值：缺了报错，小于等于零报错 */
    private static BigDecimal readRequiredNumber(Map<String, Object> data, String key, String label,
                                                 CrmApplyValidationResult result) {
        BigDecimal value = readPositiveNumber(data, key, label, result);
        if (value == null && !hasValue(data, key)) {
            result.addError(label + "不能为空");
        }
        return value;
    }

    /** 读数值：填了就必须大于零 */
    private static BigDecimal readPositiveNumber(Map<String, Object> data, String key, String label,
                                                  CrmApplyValidationResult result) {
        Object raw = data.get(key);
        if (raw == null) {
            return null;
        }
        BigDecimal value;
        try {
            value = raw instanceof BigDecimal decimal ? decimal : new BigDecimal(String.valueOf(raw).trim());
        } catch (NumberFormatException e) {
            result.addError(label + "必须是数值");
            return null;
        }
        if (value.compareTo(BigDecimal.ZERO) <= 0) {
            result.addError(label + "必须大于 0");
            return null;
        }
        return value;
    }

    /** 表单里这个键有没有填 */
    private static boolean hasValue(Map<String, Object> data, String key) {
        Object raw = data.get(key);
        if (raw == null) {
            return false;
        }
        if (raw instanceof String text) {
            return !text.isBlank();
        }
        return true;
    }

    /**
     * 解析时间。
     *
     * <p>20261103-chenweihua：前端提交的是 ISO 串（带 Z 的 UTC 或不带时区的本地时间），
     * 老数据里也可能是毫秒时间戳 —— 三种都认，认不出返回 null（由调用方报错），
     * 不做「猜一个当前时间」的处理。
     */
    private static LocalDateTime parseDateTime(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof LocalDateTime dateTime) {
            return dateTime;
        }
        if (raw instanceof Number number) {
            return LocalDateTime.ofInstant(Instant.ofEpochMilli(number.longValue()), ZoneId.systemDefault());
        }
        String text = String.valueOf(raw).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return OffsetDateTime.parse(text).toLocalDateTime();
        } catch (DateTimeParseException e) {
            // 20261103-chenweihua：不是带时区的 ISO 串，继续按无时区的解析。
        }
        try {
            return LocalDateTime.parse(text);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
