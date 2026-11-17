package org.flowengine.partner.application.cmd;

import lombok.Data;

/**
 * 培训计划取消入参（契约 05 卷 §5.5 POST /partner/training/plan/{id}/cancel）。
 * 20261116-chenweihua：reason 必填（「请填写取消原因，便于追溯」），落 note「取消原因：{reason}」。
 */
@Data
public class PartnerTrainingPlanCancelCmd {

    /** 取消原因（必填） */
    private String reason;
}