package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 完成退出入参（契约 05 卷 §5.8 POST /partner/exit/{id}/complete，真源 demo/exit.ts ExitCompleteInput）。
 * 20261116-chenweihua：operator/note；经办人与完成说明必填，另受回收全结清 + 承接全覆盖门禁。
 */
@Data
@Accessors(chain = true)
public class PartnerExitCompleteCmd {

    /** 经办人（必填） */
    private String operator;

    /** 退出完成说明（必填） */
    private String note;
}