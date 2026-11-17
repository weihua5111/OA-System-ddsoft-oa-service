package org.flowengine.partner.procurement.application.service;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.view.OpenLotView;
import org.flowengine.partner.procurement.application.view.PendingTodo;
import org.flowengine.partner.procurement.application.view.SupplierBidView;
import org.flowengine.partner.procurement.application.view.SupplierDepositView;
import org.flowengine.partner.procurement.application.view.SupplierRegistrationView;

/**
 * 供应商工作台只读服务（契约 06 卷 §6.6，token 身份 = supplier）。
 * 20261117-chenweihua：仅本人报名/投标/保证金/待办；rejectReason 仅本人可见；
 * 可参与标段给 registered/eligible 标记，预算只给 budgetHint。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
public interface TenderPortalSupplierService {

    PageResult<SupplierRegistrationView> registrations(int pageNum, int pageSize, Long supplierId);

    PageResult<SupplierBidView> bids(int pageNum, int pageSize, Long supplierId);

    PageResult<SupplierDepositView> deposits(int pageNum, int pageSize, Long supplierId);

    PageResult<OpenLotView> openLots(int pageNum, int pageSize, Long supplierId);

    PageResult<PendingTodo> todos(int pageNum, int pageSize, Long supplierId);
}