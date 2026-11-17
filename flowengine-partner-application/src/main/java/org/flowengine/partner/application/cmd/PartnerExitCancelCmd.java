package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 退出取消入参（契约 05 卷 §5.8 POST /partner/exit/{id}/cancel，真源 demo/exit.ts ExitCancelInput）。
 * 20261116-chenweihua：operator/reason；草稿/清单核查/已批准阶段可取消，操作人与原因必填。
 */
@Data
@Accessors(chain = true)
public class PartnerExitCancelCmd {

    /** 操作人（必填） */
    private String operator;

    /** 取消原因（必填） */
    private String reason;
}