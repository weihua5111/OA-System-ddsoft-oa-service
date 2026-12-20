package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.MfgBudgetItemSaveDTO;
import org.flowengine.asset.application.dto.MfgBudgetSaveDTO;
import org.flowengine.asset.application.dto.MfgOeeSaveDTO;
import org.flowengine.asset.application.dto.MfgPmSaveDTO;
import org.flowengine.asset.application.dto.MfgWoMetricSaveDTO;
import org.flowengine.asset.application.service.MfgAppService;
import org.flowengine.asset.application.vo.F1OperationVOs.OeeSummaryVO;
import org.flowengine.asset.application.vo.F1OperationVOs.PmExecuteVO;
import org.flowengine.asset.application.vo.F1OperationVOs.ReliabilityVO;
import org.flowengine.asset.application.vo.MfgBudgetItemVO;
import org.flowengine.asset.application.vo.MfgBudgetVO;
import org.flowengine.asset.application.vo.MfgOeeRecordVO;
import org.flowengine.asset.application.vo.MfgPmPlanVO;
import org.flowengine.asset.application.vo.MfgWoMetricVO;
import org.flowengine.asset.domain.model.query.MfgBudgetQuery;
import org.flowengine.asset.domain.model.query.MfgOeeQuery;
import org.flowengine.asset.domain.model.query.MfgPmQuery;
import org.flowengine.asset.domain.model.query.MfgWoMetricQuery;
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

import java.util.List;

/** 制造赛道接口。 */
@SaCheckLogin
@RestController("assetMfgController")
@RequestMapping("/asset/mfg")
@RequiredArgsConstructor
public class MfgController {

    private final MfgAppService service;

    @SaCheckPermission("asset:mfg:oee:list")
    @GetMapping("/oee/page")
    public R<PageResult<MfgOeeRecordVO>> oeePage(@RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "20") int pageSize,
                                                @RequestParam(required = false) String assetId,
                                                @RequestParam(required = false) String statDateFrom,
                                                @RequestParam(required = false) String statDateTo) {
        return R.ok(service.oeePage(AssetContextFactory.current(), pageNum, pageSize,
                new MfgOeeQuery(assetId, statDateFrom, statDateTo)));
    }

    @SaCheckPermission("asset:mfg:oee:add")
    @PostMapping("/oee/record")
    public R<MfgOeeRecordVO> oeeRecord(@RequestBody MfgOeeSaveDTO dto) {
        return R.ok(service.oeeRecord(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:mfg:oee:edit")
    @PutMapping("/oee/record/{id}")
    public R<MfgOeeRecordVO> oeeUpdate(@PathVariable String id, @RequestBody MfgOeeSaveDTO dto) {
        return R.ok(service.oeeUpdate(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:mfg:oee:remove")
    @DeleteMapping("/oee/record/{id}")
    public R<Void> oeeRemove(@PathVariable String id) {
        service.oeeRemove(AssetContextFactory.current(), id);
        return R.ok();
    }

    @SaCheckPermission("asset:mfg:oee:list")
    @GetMapping("/oee/summary")
    public R<OeeSummaryVO> oeeSummary(@RequestParam(required = false) String assetId,
                                      @RequestParam(required = false) String statDateFrom,
                                      @RequestParam(required = false) String statDateTo) {
        return R.ok(service.oeeSummary(AssetContextFactory.current(), assetId, statDateFrom, statDateTo));
    }

    @SaCheckPermission("asset:mfg:metric:list")
    @GetMapping("/metric/page")
    public R<PageResult<MfgWoMetricVO>> metricPage(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "20") int pageSize,
                                                  @RequestParam(required = false) String assetId,
                                                  @RequestParam(required = false) String woId) {
        return R.ok(service.metricPage(AssetContextFactory.current(), pageNum, pageSize,
                new MfgWoMetricQuery(assetId, woId)));
    }

    @SaCheckPermission("asset:mfg:metric:add")
    @PostMapping("/metric")
    public R<MfgWoMetricVO> metricCreate(@RequestBody MfgWoMetricSaveDTO dto) {
        return R.ok(service.metricCreate(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:mfg:metric:list")
    @GetMapping("/metric/reliability")
    public R<ReliabilityVO> reliability(@RequestParam(required = false) String assetId,
                                        @RequestParam(required = false) String from,
                                        @RequestParam(required = false) String to) {
        return R.ok(service.reliability(AssetContextFactory.current(), assetId, from, to));
    }

    @SaCheckPermission("asset:mfg:pm:list")
    @GetMapping("/pm/page")
    public R<PageResult<MfgPmPlanVO>> pmPage(@RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "20") int pageSize,
                                            @RequestParam(required = false) String keyword,
                                            @RequestParam(required = false) String status) {
        return R.ok(service.pmPage(AssetContextFactory.current(), pageNum, pageSize, new MfgPmQuery(keyword, status)));
    }

    @SaCheckPermission("asset:mfg:pm:add")
    @PostMapping("/pm")
    public R<MfgPmPlanVO> pmCreate(@RequestBody MfgPmSaveDTO dto) {
        return R.ok(service.pmCreate(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:mfg:pm:edit")
    @PutMapping("/pm/{id}")
    public R<MfgPmPlanVO> pmUpdate(@PathVariable String id, @RequestBody MfgPmSaveDTO dto) {
        return R.ok(service.pmUpdate(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:mfg:pm:execute")
    @PostMapping("/pm/{id}/execute")
    public R<PmExecuteVO> pmExecute(@PathVariable String id) {
        return R.ok(service.pmExecute(AssetContextFactory.current(), id));
    }

    @SaCheckPermission("asset:mfg:budget:list")
    @GetMapping("/budget/page")
    public R<PageResult<MfgBudgetVO>> budgetPage(@RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "20") int pageSize,
                                                @RequestParam(required = false) String keyword,
                                                @RequestParam(required = false) String fiscalYear,
                                                @RequestParam(required = false) String status) {
        return R.ok(service.budgetPage(AssetContextFactory.current(), pageNum, pageSize,
                new MfgBudgetQuery(keyword, fiscalYear, status)));
    }

    @SaCheckPermission("asset:mfg:budget:add")
    @PostMapping("/budget")
    public R<MfgBudgetVO> budgetCreate(@RequestBody MfgBudgetSaveDTO dto) {
        return R.ok(service.budgetCreate(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:mfg:budget:edit")
    @PutMapping("/budget/{id}")
    public R<MfgBudgetVO> budgetUpdate(@PathVariable String id, @RequestBody MfgBudgetSaveDTO dto) {
        return R.ok(service.budgetUpdate(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:mfg:budget:list")
    @GetMapping("/budget/{id}/items")
    public R<List<MfgBudgetItemVO>> budgetItems(@PathVariable String id) {
        return R.ok(service.budgetItems(AssetContextFactory.current(), id));
    }

    @SaCheckPermission("asset:mfg:budget:edit")
    @PostMapping("/budget/item")
    public R<MfgBudgetItemVO> budgetItemAdd(@RequestBody MfgBudgetItemSaveDTO dto) {
        return R.ok(service.budgetItemAdd(AssetContextFactory.current(), dto));
    }
}
