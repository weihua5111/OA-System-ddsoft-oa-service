package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 伙伴状态流转入参（契约 01 卷 §1.2 POST /partner/info/status）。
 * 20261116-chenweihua：reason 必填（状态流转必须留原因）；
 * 目标为 frozen/exited/blacklisted 时 reasonCode 必填且须为 status_transition_reason 枚举（N10）。
 * 校验序：存在+scope → reason → 枚举 → 状态机 → 原因码。
 */
@Data
public class PartnerStatusCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 目标状态：partner_status 枚举 */
    private String status;

    /** 流转原因（必填，落流水 newValue） */
    private String reason;

    /** 状态流转原因码（目标 frozen/exited/blacklisted 时必填） */
    private String reasonCode;
}