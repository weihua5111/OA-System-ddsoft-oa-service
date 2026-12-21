package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.DcimOperationDTOs.*;
import org.flowengine.asset.application.dto.*;
import org.flowengine.asset.application.service.DcimAppService;
import org.flowengine.asset.application.service.DcimGatewayService;
import org.flowengine.asset.application.vo.*;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.common.core.domain.R;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** DCIM 设备管理系统接口；写动作单独授权，业务动作与通用编辑权限分离。 */
@SaCheckLogin
@RestController("assetDcimController")
@RequestMapping("/asset/dcim")
@RequiredArgsConstructor
public class DcimController {

    private final DcimAppService service;
    private final DcimGatewayService gatewayService;

    @SaCheckPermission("asset:dcim:device:list")
    @GetMapping("/category/page")
    public R<PageResult<DcimCategoryVO>> categoryPage(@RequestParam(defaultValue = "1") int pageNum, @RequestParam(defaultValue = "20") int pageSize, @RequestParam(required = false) String keyword, @RequestParam(required = false) String status, @RequestParam(required = false) String refId) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.categoryPage(ctx, pageNum, pageSize, new DcimQuery(keyword, status, refId)));
    }

    @SaCheckPermission("asset:dcim:device:add")
    @PostMapping("/category")
    public R<DcimCategoryVO> categoryCreate(@RequestBody DcimCategorySaveDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.categoryCreate(ctx, dto));
    }

    @SaCheckPermission("asset:dcim:space:list")
    @GetMapping("/space/page")
    public R<PageResult<DcimSpaceNodeVO>> spacePage(@RequestParam(defaultValue = "1") int pageNum, @RequestParam(defaultValue = "20") int pageSize, @RequestParam(required = false) String keyword, @RequestParam(required = false) String status, @RequestParam(required = false) String refId) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.spacePage(ctx, pageNum, pageSize, new DcimQuery(keyword, status, refId)));
    }

    @SaCheckPermission("asset:dcim:space:add")
    @PostMapping("/space")
    public R<DcimSpaceNodeVO> spaceCreate(@RequestBody DcimSpaceNodeSaveDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.spaceCreate(ctx, dto));
    }

    @SaCheckPermission("asset:dcim:space:remove")
    @DeleteMapping("/space/{id}")
    public R<Void> spaceRemove(@PathVariable String id) {
        AssetContext ctx = AssetContextFactory.current();
        service.spaceRemove(ctx, id); return R.ok();
    }

    @SaCheckPermission("asset:dcim:device:list")
    @GetMapping("/device/page")
    public R<PageResult<DcimDeviceExtVO>> devicePage(@RequestParam(defaultValue = "1") int pageNum, @RequestParam(defaultValue = "20") int pageSize, @RequestParam(required = false) String keyword, @RequestParam(required = false) String status, @RequestParam(required = false) String refId) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.devicePage(ctx, pageNum, pageSize, new DcimQuery(keyword, status, refId)));
    }

    @SaCheckPermission("asset:dcim:device:add")
    @PostMapping("/device")
    public R<DcimDeviceExtVO> deviceCreate(@RequestBody DcimDeviceExtSaveDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.deviceCreate(ctx, dto));
    }

    @SaCheckPermission("asset:dcim:device:edit")
    @PutMapping("/device/{id}")
    public R<DcimDeviceExtVO> deviceUpdate(@PathVariable String id, @RequestBody DcimDeviceExtSaveDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.deviceUpdate(ctx, id, dto));
    }

    @SaCheckPermission("asset:dcim:device:remove")
    @DeleteMapping("/device/{id}")
    public R<Void> deviceRemove(@PathVariable String id) {
        AssetContext ctx = AssetContextFactory.current();
        service.deviceRemove(ctx, id); return R.ok();
    }

    @SaCheckPermission("asset:dcim:device:list")
    @GetMapping("/device/{id}")
    public R<DcimDeviceExtVO> deviceGet(@PathVariable String id) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.deviceGet(ctx, id));
    }

    @SaCheckPermission("asset:dcim:lifecycle:list")
    @GetMapping("/lifecycle/page")
    public R<PageResult<DcimLifecycleEventVO>> lifecyclePage(@RequestParam(defaultValue = "1") int pageNum, @RequestParam(defaultValue = "20") int pageSize, @RequestParam(required = false) String keyword, @RequestParam(required = false) String status, @RequestParam(required = false) String refId) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.lifecyclePage(ctx, pageNum, pageSize, new DcimQuery(keyword, status, refId)));
    }

    @SaCheckPermission("asset:dcim:maint:list")
    @GetMapping("/maint/page")
    public R<PageResult<DcimMaintContractVO>> maintPage(@RequestParam(defaultValue = "1") int pageNum, @RequestParam(defaultValue = "20") int pageSize, @RequestParam(required = false) String keyword, @RequestParam(required = false) String status, @RequestParam(required = false) String refId) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.maintPage(ctx, pageNum, pageSize, new DcimQuery(keyword, status, refId)));
    }

    @SaCheckPermission("asset:dcim:maint:add")
    @PostMapping("/maint")
    public R<DcimMaintContractVO> maintCreate(@RequestBody DcimMaintContractSaveDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.maintCreate(ctx, dto));
    }

    @SaCheckPermission("asset:dcim:maint:edit")
    @PutMapping("/maint/{id}")
    public R<DcimMaintContractVO> maintUpdate(@PathVariable String id, @RequestBody DcimMaintContractSaveDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.maintUpdate(ctx, id, dto));
    }

    @SaCheckPermission("asset:dcim:maint:remove")
    @DeleteMapping("/maint/{id}")
    public R<Void> maintRemove(@PathVariable String id) {
        AssetContext ctx = AssetContextFactory.current();
        service.maintRemove(ctx, id); return R.ok();
    }

    @SaCheckPermission("asset:dcim:maint:list")
    @GetMapping("/maint/{id}")
    public R<DcimMaintContractVO> maintGet(@PathVariable String id) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.maintGet(ctx, id));
    }

    @SaCheckPermission("asset:dcim:space:list")
    @GetMapping("/rack-cap/page")
    public R<PageResult<DcimRackCapVO>> rackCapPage(@RequestParam(defaultValue = "1") int pageNum, @RequestParam(defaultValue = "20") int pageSize, @RequestParam(required = false) String keyword, @RequestParam(required = false) String status, @RequestParam(required = false) String refId) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.rackCapPage(ctx, pageNum, pageSize, new DcimQuery(keyword, status, refId)));
    }

    @SaCheckPermission("asset:dcim:space:add")
    @PostMapping("/rack-cap")
    public R<DcimRackCapVO> rackCapCreate(@RequestBody DcimRackCapSaveDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.rackCapCreate(ctx, dto));
    }

    @SaCheckPermission("asset:dcim:monitor:list")
    @GetMapping("/monitor/page")
    public R<PageResult<DcimMonitorPointVO>> monitorPage(@RequestParam(defaultValue = "1") int pageNum, @RequestParam(defaultValue = "20") int pageSize, @RequestParam(required = false) String keyword, @RequestParam(required = false) String status, @RequestParam(required = false) String refId) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.monitorPage(ctx, pageNum, pageSize, new DcimQuery(keyword, status, refId)));
    }

    @SaCheckPermission("asset:dcim:monitor:add")
    @PostMapping("/monitor")
    public R<DcimMonitorPointVO> monitorCreate(@RequestBody DcimMonitorPointSaveDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.monitorCreate(ctx, dto));
    }

    @SaCheckPermission("asset:dcim:monitor:edit")
    @PutMapping("/monitor/{id}")
    public R<DcimMonitorPointVO> monitorUpdate(@PathVariable String id, @RequestBody DcimMonitorPointSaveDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.monitorUpdate(ctx, id, dto));
    }

    @SaCheckPermission("asset:dcim:monitor:remove")
    @DeleteMapping("/monitor/{id}")
    public R<Void> monitorRemove(@PathVariable String id) {
        AssetContext ctx = AssetContextFactory.current();
        service.monitorRemove(ctx, id); return R.ok();
    }

    // ---- 动环采集网关（南向适配器契约 + 北向 HTTP-JSON 上报）----

    @SaCheckPermission("asset:dcim:gateway:list")
    @GetMapping("/gateway/adapters")
    public R<?> gatewayAdapters() {
        return gatewayService.adapters();
    }

    /** 外部采集器北向上报测点；幂等 upsert，真实写库（isDemo=false），来源由采集器名标注。 */
    @SaCheckPermission("asset:dcim:gateway:report")
    @PostMapping("/gateway/report")
    public R<?> gatewayReport(@RequestParam String source,
                              @RequestParam String pointName,
                              @RequestParam(required = false) String type,
                              @RequestParam(required = false) String value,
                              @RequestParam(required = false) String threshold,
                              @RequestParam(required = false) String status,
                              @RequestParam(required = false) Long deviceId) {
        AssetContext ctx = AssetContextFactory.current();
        return gatewayService.report(ctx, source, pointName, type, value, threshold, status, deviceId);
    }

    @SaCheckPermission("asset:dcim:alert:list")
    @GetMapping("/alert/page")
    public R<PageResult<DcimAlertEventVO>> alertPage(@RequestParam(defaultValue = "1") int pageNum, @RequestParam(defaultValue = "20") int pageSize, @RequestParam(required = false) String keyword, @RequestParam(required = false) String status, @RequestParam(required = false) String refId) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.alertPage(ctx, pageNum, pageSize, new DcimQuery(keyword, status, refId)));
    }

    @SaCheckPermission("asset:dcim:alert:add")
    @PostMapping("/alert")
    public R<DcimAlertEventVO> alertCreate(@RequestBody DcimAlertEventSaveDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.alertCreate(ctx, dto));
    }

    @SaCheckPermission("asset:dcim:energy:list")
    @GetMapping("/energy/page")
    public R<PageResult<DcimEnergyMetricVO>> energyPage(@RequestParam(defaultValue = "1") int pageNum, @RequestParam(defaultValue = "20") int pageSize, @RequestParam(required = false) String keyword, @RequestParam(required = false) String status, @RequestParam(required = false) String refId) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.energyPage(ctx, pageNum, pageSize, new DcimQuery(keyword, status, refId)));
    }

    @SaCheckPermission("asset:dcim:energy:add")
    @PostMapping("/energy")
    public R<DcimEnergyMetricVO> energyCreate(@RequestBody DcimEnergyMetricSaveDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.energyCreate(ctx, dto));
    }

    @SaCheckPermission("asset:dcim:change:list")
    @GetMapping("/change/page")
    public R<PageResult<DcimChangeOrderVO>> changePage(@RequestParam(defaultValue = "1") int pageNum, @RequestParam(defaultValue = "20") int pageSize, @RequestParam(required = false) String keyword, @RequestParam(required = false) String status, @RequestParam(required = false) String refId) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.changePage(ctx, pageNum, pageSize, new DcimQuery(keyword, status, refId)));
    }

    @SaCheckPermission("asset:dcim:change:add")
    @PostMapping("/change")
    public R<DcimChangeOrderVO> changeCreate(@RequestBody DcimChangeOrderSaveDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.changeCreate(ctx, dto));
    }

    @SaCheckPermission("asset:dcim:change:edit")
    @PutMapping("/change/{id}")
    public R<DcimChangeOrderVO> changeUpdate(@PathVariable String id, @RequestBody DcimChangeOrderSaveDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.changeUpdate(ctx, id, dto));
    }

    @SaCheckPermission("asset:dcim:change:remove")
    @DeleteMapping("/change/{id}")
    public R<Void> changeRemove(@PathVariable String id) {
        AssetContext ctx = AssetContextFactory.current();
        service.changeRemove(ctx, id); return R.ok();
    }

    @SaCheckPermission("asset:dcim:oob:list")
    @GetMapping("/oob/page")
    public R<PageResult<DcimOobTaskVO>> oobPage(@RequestParam(defaultValue = "1") int pageNum, @RequestParam(defaultValue = "20") int pageSize, @RequestParam(required = false) String keyword, @RequestParam(required = false) String status, @RequestParam(required = false) String refId) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.oobPage(ctx, pageNum, pageSize, new DcimQuery(keyword, status, refId)));
    }

    @SaCheckPermission("asset:dcim:oob:add")
    @PostMapping("/oob")
    public R<DcimOobTaskVO> oobCreate(@RequestBody DcimOobTaskSaveDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.oobCreate(ctx, dto));
    }

    @SaCheckPermission("asset:dcim:duty:list")
    @GetMapping("/duty/page")
    public R<PageResult<DcimDutyRosterVO>> dutyPage(@RequestParam(defaultValue = "1") int pageNum, @RequestParam(defaultValue = "20") int pageSize, @RequestParam(required = false) String keyword, @RequestParam(required = false) String status, @RequestParam(required = false) String refId) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.dutyPage(ctx, pageNum, pageSize, new DcimQuery(keyword, status, refId)));
    }

    @SaCheckPermission("asset:dcim:duty:add")
    @PostMapping("/duty")
    public R<DcimDutyRosterVO> dutyCreate(@RequestBody DcimDutyRosterSaveDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.dutyCreate(ctx, dto));
    }

    @SaCheckPermission("asset:dcim:duty:edit")
    @PutMapping("/duty/{id}")
    public R<DcimDutyRosterVO> dutyUpdate(@PathVariable String id, @RequestBody DcimDutyRosterSaveDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.dutyUpdate(ctx, id, dto));
    }

    @SaCheckPermission("asset:dcim:duty:remove")
    @DeleteMapping("/duty/{id}")
    public R<Void> dutyRemove(@PathVariable String id) {
        AssetContext ctx = AssetContextFactory.current();
        service.dutyRemove(ctx, id); return R.ok();
    }

    @SaCheckPermission("asset:dcim:permission:list")
    @GetMapping("/permission/page")
    public R<PageResult<DcimDataPermissionVO>> permissionPage(@RequestParam(defaultValue = "1") int pageNum, @RequestParam(defaultValue = "20") int pageSize, @RequestParam(required = false) String keyword, @RequestParam(required = false) String status, @RequestParam(required = false) String refId) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.permissionPage(ctx, pageNum, pageSize, new DcimQuery(keyword, status, refId)));
    }

    @SaCheckPermission("asset:dcim:permission:add")
    @PostMapping("/permission")
    public R<DcimDataPermissionVO> permissionCreate(@RequestBody DcimDataPermissionSaveDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.permissionCreate(ctx, dto));
    }

    @SaCheckPermission("asset:dcim:permission:edit")
    @PutMapping("/permission/{id}")
    public R<DcimDataPermissionVO> permissionUpdate(@PathVariable String id, @RequestBody DcimDataPermissionSaveDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.permissionUpdate(ctx, id, dto));
    }

    @SaCheckPermission("asset:dcim:permission:remove")
    @DeleteMapping("/permission/{id}")
    public R<Void> permissionRemove(@PathVariable String id) {
        AssetContext ctx = AssetContextFactory.current();
        service.permissionRemove(ctx, id); return R.ok();
    }

    @SaCheckPermission("asset:dcim:dual:list")
    @GetMapping("/dual/page")
    public R<PageResult<DcimDualControlVO>> dualPage(@RequestParam(defaultValue = "1") int pageNum, @RequestParam(defaultValue = "20") int pageSize, @RequestParam(required = false) String keyword, @RequestParam(required = false) String status, @RequestParam(required = false) String refId) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.dualPage(ctx, pageNum, pageSize, new DcimQuery(keyword, status, refId)));
    }

    @SaCheckPermission("asset:dcim:dual:add")
    @PostMapping("/dual")
    public R<DcimDualControlVO> dualCreate(@RequestBody DcimDualControlSaveDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.dualCreate(ctx, dto));
    }

    @SaCheckPermission("asset:dcim:visitor:list")
    @GetMapping("/visitor/page")
    public R<PageResult<DcimVisitorBookingVO>> visitorPage(@RequestParam(defaultValue = "1") int pageNum, @RequestParam(defaultValue = "20") int pageSize, @RequestParam(required = false) String keyword, @RequestParam(required = false) String status, @RequestParam(required = false) String refId) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.visitorPage(ctx, pageNum, pageSize, new DcimQuery(keyword, status, refId)));
    }

    @SaCheckPermission("asset:dcim:visitor:add")
    @PostMapping("/visitor")
    public R<DcimVisitorBookingVO> visitorCreate(@RequestBody DcimVisitorBookingSaveDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.visitorCreate(ctx, dto));
    }

    @SaCheckPermission("asset:dcim:discovery:list")
    @GetMapping("/discovery/page")
    public R<PageResult<DcimDiscoveryTaskVO>> discoveryPage(@RequestParam(defaultValue = "1") int pageNum, @RequestParam(defaultValue = "20") int pageSize, @RequestParam(required = false) String keyword, @RequestParam(required = false) String status, @RequestParam(required = false) String refId) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.discoveryPage(ctx, pageNum, pageSize, new DcimQuery(keyword, status, refId)));
    }

    @SaCheckPermission("asset:dcim:discovery:add")
    @PostMapping("/discovery")
    public R<DcimDiscoveryTaskVO> discoveryCreate(@RequestBody DcimDiscoveryTaskSaveDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.discoveryCreate(ctx, dto));
    }

    @SaCheckPermission("asset:dcim:discovery:list")
    @GetMapping("/diff/page")
    public R<PageResult<DcimDiscoveryDiffVO>> diffPage(@RequestParam(defaultValue = "1") int pageNum, @RequestParam(defaultValue = "20") int pageSize, @RequestParam(required = false) String keyword, @RequestParam(required = false) String status, @RequestParam(required = false) String refId) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.diffPage(ctx, pageNum, pageSize, new DcimQuery(keyword, status, refId)));
    }

    @SaCheckPermission("asset:dcim:report:list")
    @GetMapping("/report/page")
    public R<PageResult<DcimReportVO>> reportPage(@RequestParam(defaultValue = "1") int pageNum, @RequestParam(defaultValue = "20") int pageSize, @RequestParam(required = false) String keyword, @RequestParam(required = false) String status, @RequestParam(required = false) String refId) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.reportPage(ctx, pageNum, pageSize, new DcimQuery(keyword, status, refId)));
    }

    @SaCheckPermission("asset:dcim:device:transition")
    @PostMapping("/device/{id}/transition")
    public R<DcimDeviceExtVO> deviceTransition(@PathVariable String id, @RequestBody TransitionDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.deviceTransition(ctx, id, dto));
    }

    @SaCheckPermission("asset:dcim:alert:confirm")
    @PostMapping("/alert/{id}/confirm")
    public R<DcimAlertEventVO> alertConfirm(@PathVariable String id) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.alertConfirm(ctx, id));
    }

    @SaCheckPermission("asset:dcim:alert:assign")
    @PostMapping("/alert/{id}/assign")
    public R<DcimAlertEventVO> alertAssign(@PathVariable String id, @RequestBody AssignDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.alertAssign(ctx, id, dto));
    }

    @SaCheckPermission("asset:dcim:alert:close")
    @PostMapping("/alert/{id}/close")
    public R<DcimAlertEventVO> alertClose(@PathVariable String id, @RequestBody CloseDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.alertClose(ctx, id, dto));
    }

    @SaCheckPermission("asset:dcim:change:submit")
    @PostMapping("/change/{id}/submit")
    public R<DcimChangeOrderVO> changeSubmit(@PathVariable String id, @RequestBody SubmitDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.changeSubmit(ctx, id, dto));
    }

    @SaCheckPermission("asset:dcim:oob:execute")
    @PostMapping("/oob/{id}/execute")
    public R<DcimOobTaskVO> oobExecute(@PathVariable String id, @RequestBody ExecuteDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.oobExecute(ctx, id, dto));
    }

    @SaCheckPermission("asset:dcim:dual:review")
    @PostMapping("/dual/{id}/review")
    public R<DcimDualControlVO> dualReview(@PathVariable String id, @RequestBody ReviewDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.dualReview(ctx, id, dto));
    }

    @SaCheckPermission("asset:dcim:visitor:approve")
    @PostMapping("/visitor/{id}/approve")
    public R<DcimVisitorBookingVO> visitorApprove(@PathVariable String id, @RequestBody ApproveDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.visitorApprove(ctx, id, dto));
    }

    @SaCheckPermission("asset:dcim:visitor:access")
    @PostMapping("/visitor/{id}/access")
    public R<DcimVisitorBookingVO> visitorAccess(@PathVariable String id, @RequestBody AccessDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.visitorAccess(ctx, id, dto));
    }

    @SaCheckPermission("asset:dcim:discovery:confirm")
    @PostMapping("/diff/{id}/confirm")
    public R<DcimDiscoveryDiffVO> diffConfirm(@PathVariable String id, @RequestBody DiffConfirmDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.diffConfirm(ctx, id, dto));
    }

    @SaCheckPermission("asset:dcim:floorplan:list")
    @GetMapping("/floorplan")
    public R<DcimFloorplanVO> floorplanGet(@RequestParam(defaultValue = "default") String drawingName) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.floorplanGet(ctx, drawingName));
    }

    @SaCheckPermission("asset:dcim:floorplan:edit")
    @PutMapping("/floorplan")
    public R<DcimFloorplanVO> floorplanSave(@RequestBody DcimFloorplanSaveDTO dto) {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.floorplanSave(ctx, dto));
    }

    @SaCheckPermission("asset:dcim:report:list")
    @GetMapping("/report/summary")
    public R<DcimSummaryVO> reportSummary() {
        AssetContext ctx = AssetContextFactory.current();
        return R.ok(service.reportSummary(ctx));
    }

}