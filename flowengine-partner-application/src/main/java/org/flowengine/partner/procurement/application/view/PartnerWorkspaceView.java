package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

/**
 * 生态伙伴工作台投影（契约 06 卷 §6.6，附录 A PartnerWorkspaceView）。
 * 20261117-chenweihua：报备/联合营销/分润/工单/培训摘要 + 本人待办；明细跳转伙伴域既有页面。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class PartnerWorkspaceView {

    private String partnerId;
    private String partnerName;
    private String grade;
    private Integer dealCount = 0;
    private String lastDealAt;
    private Integer campaignCount = 0;
    private Integer commissionCount = 0;
    private Integer commissionPending = 0;
    private Integer ticketOpen = 0;
    private Integer trainingDone = 0;
    private List<PendingTodo> todos = new ArrayList<>();
}