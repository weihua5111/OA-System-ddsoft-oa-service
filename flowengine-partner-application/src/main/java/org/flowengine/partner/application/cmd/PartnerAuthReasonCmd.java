package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 授权状态动作入参（契约 03 卷 §3.2 suspend / resume / terminate 共用）。
 * 20261116-chenweihua：suspend / terminate 原因必填；resume 不收原因（清空暂停原因）。
 */
@Data
public class PartnerAuthReasonCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 授权 id（必带） */
    private Long id;

    /** 原因（suspend / terminate 必填） */
    private String reason;
}
