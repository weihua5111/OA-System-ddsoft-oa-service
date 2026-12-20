package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.SelfServiceTaskSaveDTO;
import org.flowengine.asset.application.service.SelfServiceAppService;
import org.flowengine.asset.application.vo.AssetInfoVO;
import org.flowengine.asset.application.vo.BillVO;
import org.flowengine.asset.application.vo.SelfServiceTaskVO;
import org.flowengine.common.core.domain.R;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** F0-3 员工自助接口（6 端点）。个人数据一律按登录用户过滤。 */
@SaCheckLogin
@RestController("assetSelfServiceController")
@RequestMapping("/asset/self")
@RequiredArgsConstructor
public class SelfServiceController {

    private final SelfServiceAppService service;

    @SaCheckPermission("asset:self:list")
    @GetMapping("/my-assets")
    public R<PageResult<AssetInfoVO>> myAssets(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "20") int pageSize,
                                               @RequestParam(required = false) String keyword) {
        return R.ok(service.myAssets(AssetContextFactory.current(), pageNum, pageSize, keyword));
    }

    @SaCheckPermission("asset:self:list")
    @GetMapping("/my-bills")
    public R<PageResult<BillVO>> myBills(@RequestParam(defaultValue = "1") int pageNum,
                                        @RequestParam(defaultValue = "20") int pageSize,
                                        @RequestParam(required = false) String status) {
        return R.ok(service.myBills(AssetContextFactory.current(), pageNum, pageSize, status));
    }

    @SaCheckPermission("asset:self:list")
    @GetMapping("/my-tasks")
    public R<PageResult<SelfServiceTaskVO>> myTasks(@RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "20") int pageSize,
                                                    @RequestParam(required = false) String status) {
        return R.ok(service.myTasks(AssetContextFactory.current(), pageNum, pageSize, status));
    }

    @SaCheckPermission("asset:self:confirm")
    @PostMapping("/confirm/{id}")
    public R<SelfServiceTaskVO> confirm(@PathVariable String id) {
        return R.ok(service.confirm(AssetContextFactory.current(), id));
    }

    @SaCheckPermission("asset:self:distribute")
    @PostMapping("/task")
    public R<SelfServiceTaskVO> distribute(@RequestBody SelfServiceTaskSaveDTO dto) {
        return R.ok(service.distribute(AssetContextFactory.current(), dto));
    }
}
