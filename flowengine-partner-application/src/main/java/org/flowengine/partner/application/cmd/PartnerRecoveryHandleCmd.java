package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 回收项处理入参（契约 05 卷 §5.8 POST /partner/exit/recovery/{id}/handle|recover|write-off，
 * 真源 demo/exit.ts RecoveryHandleInput）。
 * 20261116-chenweihua：handler/note；启动回收负责人必填（note 可选），确认回收/核销负责人 + 说明必填。
 */
@Data
@Accessors(chain = true)
public class PartnerRecoveryHandleCmd {

    /** 回收负责人 / 核销经办人 */
    private String handler;

    /** 回收说明 / 核销原因 */
    private String note;
}