package org.flowengine.crm.application.export;

import org.flowengine.crm.domain.enums.ApprovalBizTypeEnum;
import org.flowengine.crm.domain.enums.ApprovalStatusEnum;
import org.flowengine.crm.domain.enums.CallRecordDirectionEnum;
import org.flowengine.crm.domain.enums.CallRecordStatusEnum;
import org.flowengine.crm.domain.enums.CampaignStatusEnum;
import org.flowengine.crm.domain.enums.CustomerCareStatusEnum;
import org.flowengine.crm.domain.enums.CustomerCareTypeEnum;
import org.flowengine.crm.domain.enums.CustomerLevelEnum;
import org.flowengine.crm.domain.enums.CustomerSourceEnum;
import org.flowengine.crm.domain.enums.CustomerStatusEnum;
import org.flowengine.crm.domain.enums.CustomerTypeEnum;
import org.flowengine.crm.domain.enums.ExpenseStatusEnum;
import org.flowengine.crm.domain.enums.ExpenseTypeEnum;
import org.flowengine.crm.domain.enums.FinanceApprovalStatusEnum;
import org.flowengine.crm.domain.enums.FollowBizTypeEnum;
import org.flowengine.crm.domain.enums.FollowTypeEnum;
import org.flowengine.crm.domain.enums.InvoiceStatusEnum;
import org.flowengine.crm.domain.enums.InvoiceTypeEnum;
import org.flowengine.crm.domain.enums.LeadStatusEnum;
import org.flowengine.crm.domain.enums.MassSendStatusEnum;
import org.flowengine.crm.domain.enums.OpportunityStageEnum;
import org.flowengine.crm.domain.enums.OpportunityStatusEnum;
import org.flowengine.crm.domain.enums.OrderDeliveryStatusEnum;
import org.flowengine.crm.domain.enums.OrderPayStatusEnum;
import org.flowengine.crm.domain.enums.OrderStatusEnum;
import org.flowengine.crm.domain.enums.OverdueStatusEnum;
import org.flowengine.crm.domain.enums.PaymentMethodEnum;
import org.flowengine.crm.domain.enums.PaymentPlanStatusEnum;
import org.flowengine.crm.domain.enums.PaymentTypeEnum;
import org.flowengine.crm.domain.enums.RecordProcessStatusEnum;
import org.flowengine.crm.domain.enums.ScheduleStatusEnum;
import org.flowengine.crm.domain.enums.SmsRecordStatusEnum;
import org.flowengine.crm.domain.enums.TaskStatusEnum;
import org.flowengine.crm.domain.enums.TaskTypeEnum;
import org.flowengine.crm.domain.enums.WorkOrderPriorityEnum;
import org.flowengine.crm.domain.enums.WorkOrderStatusEnum;
import org.flowengine.crm.domain.enums.WorkOrderTypeEnum;
import org.flowengine.crm.domain.enums.WorkReportStatusEnum;
import org.flowengine.crm.domain.enums.WorkReportTypeEnum;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 状态码 → 展示文案的注册表。
 *
 * <p>20261026-chenweihua：导出文件里写的是用户在看的那张表的内容，
 * 表格里状态显示「已通过」，导出文件里就不该写 {@code approved} ——
 * 用户拿到的 CSV 是要给业务同事看的，业务同事不认识状态码。
 *
 * <p><b>用「码 → 文案」的全局映射而不是「字段 → 码 → 文案」</b>：
 * 同一个码在不同枚举里含义一致（{@code approved} 在审批状态与财务审批状态里都是「已通过」），
 * 而「字段 → 码」的反查要在 43 个枚举 × 每个字段里配一遍，
 * 枚举一加字段就漏配 —— 漏配的那列导出来就是个裸码，用户一眼看出不一致。
 *
 * <p>映射表在容器启动后固定不变（枚举是编译期常量），所以用不可变 Map 缓存，不每次导出重建。
 */
@Component("crmExportLabelRegistry")
public class CrmExportLabelRegistry {

    /** 参与映射的 CRM 枚举（不是所有枚举都有 code/label，取不到的会被跳过） */
    private static final List<Class<?>> LABELLED_ENUMS = List.of(
            ApprovalStatusEnum.class,
            ApprovalBizTypeEnum.class,
            FinanceApprovalStatusEnum.class,
            OrderStatusEnum.class,
            OrderPayStatusEnum.class,
            OrderDeliveryStatusEnum.class,
            PaymentMethodEnum.class,
            PaymentPlanStatusEnum.class,
            // 20261030-chenweihua（BP-11）：回款类型与逾期状态
            PaymentTypeEnum.class,
            OverdueStatusEnum.class,
            InvoiceStatusEnum.class,
            InvoiceTypeEnum.class,
            ExpenseStatusEnum.class,
            ExpenseTypeEnum.class,
            CustomerStatusEnum.class,
            CustomerTypeEnum.class,
            CustomerLevelEnum.class,
            CustomerSourceEnum.class,
            LeadStatusEnum.class,
            OpportunityStageEnum.class,
            OpportunityStatusEnum.class,
            FollowTypeEnum.class,
            FollowBizTypeEnum.class,
            TaskStatusEnum.class,
            TaskTypeEnum.class,
            ScheduleStatusEnum.class,
            WorkReportStatusEnum.class,
            WorkReportTypeEnum.class,
            WorkOrderStatusEnum.class,
            WorkOrderTypeEnum.class,
            WorkOrderPriorityEnum.class,
            CampaignStatusEnum.class,
            CustomerCareStatusEnum.class,
            CustomerCareTypeEnum.class,
            MassSendStatusEnum.class,
            CallRecordStatusEnum.class,
            CallRecordDirectionEnum.class,
            SmsRecordStatusEnum.class,
            RecordProcessStatusEnum.class
    );

    /** 码 → 文案 */
    private final Map<String, String> labels = buildLabels();

    /**
     * 查展示文案。
     *
     * @param code 存储值（状态码等）
     * @return 展示文案；不是已知状态码时原样返回
     */
    public String labelOf(String code) {
        if (code == null || code.isEmpty()) {
            return "";
        }
        return labels.getOrDefault(code, code);
    }

    /**
     * 建码 → 文案映射。
     *
     * <p>同一个码被多个枚举声明时保留先注册的那个：CRM 里这些码的文案是一致的，
     * 真出现不一致时取先注册的那个也只是文案二选一，不会让导出整体失败。
     */
    private Map<String, String> buildLabels() {
        Map<String, String> result = new LinkedHashMap<>();
        for (Class<?> enumType : LABELLED_ENUMS) {
            for (Object constant : enumType.getEnumConstants()) {
                String code = readString(constant, "getCode");
                String label = readString(constant, "getLabel");
                if (code == null || label == null || code.isEmpty()) {
                    continue;
                }
                result.putIfAbsent(code, label);
            }
        }
        return Collections.unmodifiableMap(result);
    }

    /** 反射读枚举的 code / label；没有这两个方法返回 null（该枚举不参与映射） */
    private String readString(Object constant, String getter) {
        try {
            Object value = constant.getClass().getMethod(getter).invoke(constant);
            return value == null ? null : String.valueOf(value);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** 供测试与排查使用 */
    public Map<String, String> allLabels() {
        return labels;
    }
}
