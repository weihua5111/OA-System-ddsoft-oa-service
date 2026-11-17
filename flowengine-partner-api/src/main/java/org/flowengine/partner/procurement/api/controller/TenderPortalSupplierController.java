package org.flowengine.partner.procurement.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.service.TenderPortalSupplierService;
import org.flowengine.partner.procurement.application.view.OpenLotView;
import org.flowengine.partner.procurement.application.view.PendingTodo;
import org.flowengine.partner.procurement.application.view.SupplierBidView;
import org.flowengine.partner.procurement.application.view.SupplierDepositView;
import org.flowengine.partner.procurement.application.view.SupplierRegistrationView;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 供应商工作台接口（契约 06 卷 §6.6，token 身份 = supplier）。
 * 20261117-chenweihua：supplierId 由认证门户会话传入，服务端按身份过滤 + 投影裁剪（P8）；
 * 仅本人报名/投标/保证金/待办，list 顶层 rows。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Slf4j
@RestController("tenderPortalSupplierController")
@RequestMapping("/partner/procurement/supplier")
@RequiredArgsConstructor
@SaCheckLogin
public class TenderPortalSupplierController {

    private final TenderPortalSupplierService portalSupplierService;

    @GetMapping("/registrations")
    public TableDataInfo<SupplierRegistrationView> registrations(@RequestParam(defaultValue = "1") int pageNum,
                                                                 @RequestParam(defaultValue = "10") int pageSize,
                                                                 @RequestParam Long supplierId) {
        PageResult<SupplierRegistrationView> result = portalSupplierService.registrations(pageNum, pageSize, supplierId);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @GetMapping("/bids")
    public TableDataInfo<SupplierBidView> bids(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "10") int pageSize,
                                               @RequestParam Long supplierId) {
        PageResult<SupplierBidView> result = portalSupplierService.bids(pageNum, pageSize, supplierId);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @GetMapping("/deposits")
    public TableDataInfo<SupplierDepositView> deposits(@RequestParam(defaultValue = "1") int pageNum,
                                                       @RequestParam(defaultValue = "10") int pageSize,
                                                       @RequestParam Long supplierId) {
        PageResult<SupplierDepositView> result = portalSupplierService.deposits(pageNum, pageSize, supplierId);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @GetMapping("/open-lots")
    public TableDataInfo<OpenLotView> openLots(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "10") int pageSize,
                                               @RequestParam Long supplierId) {
        PageResult<OpenLotView> result = portalSupplierService.openLots(pageNum, pageSize, supplierId);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @GetMapping("/todos")
    public TableDataInfo<PendingTodo> todos(@RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "10") int pageSize,
                                            @RequestParam Long supplierId) {
        PageResult<PendingTodo> result = portalSupplierService.todos(pageNum, pageSize, supplierId);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }
}