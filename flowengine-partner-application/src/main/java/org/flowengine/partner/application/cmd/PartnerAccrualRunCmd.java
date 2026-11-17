package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 执行计提入参（契约 04 卷 §4.2 POST /partner/incentive/accrual/run，落库覆盖旧计提）。
 * 20261116-chenweihua：政策必须 active；同政策已有计提时警告并覆盖（软删旧记录再插新）。
 */
@Data
public class PartnerAccrualRunCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 政策 id（必填） */
    private Long policyId;
}