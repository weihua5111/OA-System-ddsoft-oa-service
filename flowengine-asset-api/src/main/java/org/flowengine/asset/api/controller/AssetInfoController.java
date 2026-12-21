package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.service.AssetCommandAppService;
import org.flowengine.asset.application.service.AssetIds;
import org.flowengine.asset.application.service.AssetQueryAppService;
import org.flowengine.asset.application.vo.AssetDetailVO;
import org.flowengine.asset.application.vo.AssetEventVO;
import org.flowengine.asset.application.vo.AssetInfoVO;
import org.flowengine.asset.application.vo.AssetLifecycleVO;
import org.flowengine.asset.application.vo.AssetOverviewVO;
import org.flowengine.asset.application.vo.AuditLogVO;
import org.flowengine.asset.application.vo.BatchResultVO;
import org.flowengine.asset.application.vo.BillVO;
import org.flowengine.asset.application.vo.DepreciationVO;
import org.flowengine.asset.application.vo.ExportTaskVO;
import org.flowengine.asset.domain.model.query.AssetInfoQuery;
import org.flowengine.asset.domain.model.query.EventQuery;
import org.flowengine.common.core.domain.R;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 资产台账接口（11 端点）。20261219-chenweihua：建卡端点按 Spec 不暴露。
 */
@SaCheckLogin
@RestController("assetInfoController")
@RequestMapping("/asset/info")
@RequiredArgsConstructor
public class AssetInfoController {

    private final AssetQueryAppService queryAppService;
    private final AssetCommandAppService commandAppService;

    @SaCheckPermission("asset:info:list")
    @GetMapping("/page")
    public R<PageResult<AssetInfoVO>> page(@RequestParam(defaultValue = "1") int pageNum,
                                           @RequestParam(defaultValue = "20") int pageSize,
                                           @RequestParam(required = false) String keyword,
                                           @RequestParam(required = false) String categoryId,
                                           @RequestParam(required = false) String deptId,
                                           @RequestParam(required = false) String locationId,
                                           @RequestParam(required = false) String status,
                                           @RequestParam(required = false) String useStatus,
                                           @RequestParam(required = false) String ownerUserId,
                                           @RequestParam(required = false) String criticality,
                                           @RequestParam(required = false) String sort) {
        AssetInfoQuery query = new AssetInfoQuery(keyword, parseId(categoryId), parseId(deptId),
                parseId(locationId), status, useStatus, parseId(ownerUserId), criticality,
                sort, List.of(), List.of());
        return R.ok(queryAppService.page(AssetContextFactory.current(), pageNum, pageSize, query));
    }

    @SaCheckPermission("asset:info:list")
    @GetMapping("/{id}")
    public R<AssetDetailVO> detail(@PathVariable String id) {
        return R.ok(queryAppService.detail(AssetContextFactory.current(), id));
    }

    @SaCheckPermission("asset:info:list")
    @GetMapping("/{id}/overview")
    public R<AssetOverviewVO> overview(@PathVariable String id) {
        return R.ok(queryAppService.overview(AssetContextFactory.current(), id));
    }

    @SaCheckPermission("asset:info:edit")
    @PutMapping("/{id}")
    public R<AssetDetailVO> edit(@PathVariable String id, @RequestBody Map<String, Object> body) {
        return R.ok(commandAppService.edit(AssetContextFactory.current(), id, body));
    }

    @SaCheckPermission("asset:info:edit")
    @PostMapping("/batch-update")
    @SuppressWarnings("unchecked")
    public R<BatchResultVO> batchUpdate(@RequestBody Map<String, Object> body) {
        if (body == null || !(body.get("ids") instanceof List<?> rawIds)
                || !(body.get("patch") instanceof Map<?, ?> rawPatch)) {
            return R.fail("[ASSET_001] ids 与 patch 不能为空");
        }
        List<String> ids = rawIds.stream().map(String::valueOf).toList();
        Map<String, Object> patch = (Map<String, Object>) rawPatch;
        return R.ok(commandAppService.batchUpdate(AssetContextFactory.current(), ids, patch));
    }

    @SaCheckPermission("asset:info:list")
    @GetMapping("/{id}/events")
    public R<PageResult<AssetEventVO>> events(@PathVariable String id,
                                               @RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "20") int pageSize,
                                               @RequestParam(required = false) String eventType) {
        return R.ok(queryAppService.events(AssetContextFactory.current(), id, pageNum, pageSize,
                new EventQuery(eventType, null, null)));
    }

    @SaCheckPermission("asset:info:list")
    @GetMapping("/{id}/bills")
    public R<List<BillVO>> bills(@PathVariable String id) {
        return R.ok(queryAppService.bills(AssetContextFactory.current(), id));
    }

    @SaCheckPermission("asset:info:list")
    @GetMapping("/{id}/depreciations")
    public R<List<DepreciationVO>> depreciations(@PathVariable String id) {
        return R.ok(queryAppService.depreciations(AssetContextFactory.current(), id));
    }

    @SaCheckPermission("asset:info:list")
    @GetMapping("/{id}/audit")
    public R<List<AuditLogVO>> audit(@PathVariable String id) {
        return R.ok(queryAppService.auditTrail(AssetContextFactory.current(), id));
    }

    @SaCheckPermission("asset:info:list")
    @GetMapping("/{id}/lifecycle")
    public R<AssetLifecycleVO> lifecycle(@PathVariable String id) {
        return R.ok(queryAppService.lifecycle(AssetContextFactory.current(), id));
    }

    @SaCheckPermission("asset:info:export")
    @GetMapping("/export")
    public R<ExportTaskVO> export(@RequestParam(required = false) String keyword,
                                  @RequestParam(required = false) String categoryId) {
        return R.ok(queryAppService.export(AssetContextFactory.current(), keyword, categoryId));
    }

    private Long parseId(String value) {
        return AssetIds.parseOptional(value);
    }
}
