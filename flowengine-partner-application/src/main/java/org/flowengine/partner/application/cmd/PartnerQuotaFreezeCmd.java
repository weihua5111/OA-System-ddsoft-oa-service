package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 配额冻结/解冻入参（契约 04 卷 §4.6.7 POST /partner/quota/freeze）。
 * 20261116-chenweihua：冻结必须写原因；已过期/已结束的配额不能冻结；
 * status 在 active↔frozen 切换，写 change_log freeze/unfreeze 留痕。
 */
@Data
public class PartnerQuotaFreezeCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 配额 id（必填） */
    private Long quotaId;

    /** true 冻结 / false 解冻（必填） */
    private Boolean frozen;

    /** 冻结原因（冻结时必填） */
    private String reason;
}