package org.flowengine.crm.domain.apply;

import org.flowengine.crm.domain.entity.FeCrmApproval;
import org.flowengine.crm.domain.enums.ApprovalBizTypeEnum;

/**
 * 办公申请单字段 → 审批单实体的写入（BP-03）。
 *
 * <p>20261103-chenweihua：**按申请单类型逐类写入** ——
 * 一张请假单只写请假那几列，出差单只写出差那几列。
 * 不是「把字段组里的 17 个值全拷过去」，那样会出现：
 * 提交一次出差单把之前的请假类型冲掉（值是 null，覆盖掉旧值），
 * 或者更糟 —— 别的类型的单据也带上这些列，列表上就是一堆噪音。
 */
public final class CrmApplyFields {

    private CrmApplyFields() {
    }

    /**
     * 把申请单字段写进审批单实体。
     *
     * @param entity 审批单实体
     * @param fields 申请单字段组（bizType 为空表示不是办公申请单，什么都不写）
     */
    public static void apply(FeCrmApproval entity, CrmApplyFieldSet fields) {
        if (entity == null || fields == null || fields.getBizType() == null) {
            return;
        }
        ApprovalBizTypeEnum type = ApprovalBizTypeEnum.ofCode(fields.getBizType());
        if (type == null) {
            return;
        }
        switch (type) {
            case LEAVE -> {
                entity.setLeaveType(fields.getLeaveType());
                entity.setLeaveDays(fields.getLeaveDays());
                entity.setLeaveReason(fields.getLeaveReason());
                entity.setStartTime(fields.getStartTime());
                entity.setEndTime(fields.getEndTime());
            }
            case TRAVEL -> {
                entity.setTravelDays(fields.getTravelDays());
                entity.setTravelReason(fields.getTravelReason());
                entity.setTravelAddress(fields.getTravelAddress());
                entity.setTravelBudget(fields.getTravelBudget());
                entity.setStartTime(fields.getStartTime());
                entity.setEndTime(fields.getEndTime());
            }
            case LOAN -> {
                entity.setLoanType(fields.getLoanType());
                entity.setLoanAmount(fields.getLoanAmount());
                entity.setLoanReason(fields.getLoanReason());
                entity.setUrgency(fields.getUrgency());
            }
            case REQUEST -> {
                entity.setInstructContent(fields.getInstructContent());
                entity.setUrgency(fields.getUrgency());
            }
            case VISIT -> {
                entity.setVisitCustomer(fields.getVisitCustomer());
                entity.setVisitReason(fields.getVisitReason());
                entity.setVisitTime(fields.getVisitTime());
            }
            default -> {
                // 20261103-chenweihua：订单 / 回款 / 退款 / 报销不写申请单专有列。
            }
        }
    }
}
