package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.MaintPlanSaveDTO;
import org.flowengine.asset.application.dto.StatusDTO;
import org.flowengine.asset.application.service.MaintPlanAppService;
import org.flowengine.asset.application.vo.MaintPlanVO;
import org.flowengine.asset.domain.model.query.MaintPlanQuery;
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

import java.util.Map;

/**
 * 维保计划接口（5 端点）。
 */
@SaCheckLogin
@RestController("assetMaintPlanController")
@RequestMapping("/asset/maint-plan")
@RequiredArgsConstructor
public class MaintPlanController {

    private final MaintPlanAppService maintPlanAppService;

    @SaCheckPermission("asset:maintPlan:list")
    @GetMapping("/page")
    public R<PageResult<MaintPlanVO>> page(@RequestParam(defaultValue = "1") int pageNum,
                                           @RequestParam(defaultValue = "20") int pageSize,
                                           @RequestParam(required = false) String keyword,
                                           @RequestParam(required = false) String status,
                                           @RequestParam(required = false) String triggerType) {
        return R.ok(maintPlanAppService.page(AssetContextFactory.current(), pageNum, pageSize,
                new MaintPlanQuery(keyword, status, triggerType)));
    }

    @SaCheckPermission("asset:maintPlan:add")
    @PostMapping
    public R<MaintPlanVO> add(@RequestBody MaintPlanSaveDTO dto) {
        return R.ok(maintPlanAppService.create(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:maintPlan:edit")
    @PutMapping("/{id}")
    public R<MaintPlanVO> update(@PathVariable String id, @RequestBody MaintPlanSaveDTO dto) {
        return R.ok(maintPlanAppService.update(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:maintPlan:edit")
    @PutMapping("/{id}/status")
    public R<MaintPlanVO> status(@PathVariable String id, @RequestBody StatusDTO dto) {
        return R.ok(maintPlanAppService.status(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:maintPlan:trigger")
    @PostMapping("/{id}/trigger")
    public R<Map<String, Object>> trigger(@PathVariable String id) {
        return R.ok(maintPlanAppService.trigger(AssetContextFactory.current(), id));
    }
}
