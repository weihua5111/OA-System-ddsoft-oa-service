package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

/**
 * 渠道商工作台投影（契约 06 卷 §6.6，附录 A DealerWorkspaceView）。
 * 20261117-chenweihua：按 partnerId 聚合伙伴域投影（授权/库存/POS/促销/返利/对账）+ 本人待办；
 * 摘要 + 入口，明细跳转伙伴域既有页面，不重做明细接口；无授权时 authStatus = 未申请。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class DealerWorkspaceView {

    private String partnerId;
    private String partnerName;
    private String grade;
    private String authStatus;
    private String authNo;
    private Integer stockReportCount = 0;
    private String lastStockAt;
    private Integer posImportCount = 0;
    private Integer campaignCount = 0;
    private Integer rebatePending = 0;
    private Integer statementCount = 0;
    private List<PendingTodo> todos = new ArrayList<>();
}