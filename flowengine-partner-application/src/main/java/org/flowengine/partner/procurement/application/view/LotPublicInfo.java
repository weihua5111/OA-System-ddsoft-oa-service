package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 标段公开信息内联形状（契约 06 卷 §6.6，附录 A）。
 * 20261117-chenweihua：最高限价不外露，预算只给 budgetHint 四档区间提示。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class LotPublicInfo {

    private String lotNo;
    private String title;
    private Integer itemCount = 0;
    private String registerDeadline;
    private String bidDeadline;
    private String budgetHint;
}