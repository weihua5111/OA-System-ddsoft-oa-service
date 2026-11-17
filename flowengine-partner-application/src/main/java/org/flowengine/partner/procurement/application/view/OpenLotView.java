package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 供应商可参与标段投影（契约 06 卷 §6.6，附录 A OpenLotView）。
 * 20261117-chenweihua：全部标段 + 本人 registered/eligible 标记；预算只给 budgetHint 四档，
 * 最高限价不外露；不合格给原因（黑名单/品类准入）。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class OpenLotView {

    private String lotId;
    private String projectId;
    private String projectName;
    private String lotNo;
    private String lotTitle;
    private String category;
    private String categoryName;
    private String registerDeadline;
    private String bidDeadline;
    private String budgetHint;
    private Boolean registered = false;
    private Boolean eligible = false;
    private String ineligibleReason;
}