package org.flowengine.partner.procurement.application.service;

/**
 * 内部角色待办计数（契约 06 §6.9，pendingActionsOf 口径）。
 *
 * <p>buyer/agent＝草稿公告＋待审报名＋未完成评标＋待批定标；supervisor＝异议中定标＋审计条目总数；
 * expert/judge＝未出报告评标；其他角色 0。对外工作台待办走 identity 族（§6.6），不在此接口。</p>
 */
public interface TenderTodoService {

    int count(String role);
}
