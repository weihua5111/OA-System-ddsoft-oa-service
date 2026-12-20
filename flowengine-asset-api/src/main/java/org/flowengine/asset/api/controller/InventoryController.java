package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.F0OperationDTOs.DiffConfirmDTO;
import org.flowengine.asset.application.dto.F0OperationDTOs.InventoryTaskDTO;
import org.flowengine.asset.application.vo.F0OperationVOs.InventoryListsVO;
import org.flowengine.asset.application.service.InventoryAppService;
import org.flowengine.asset.application.vo.InventoryTaskVO;
import org.flowengine.asset.domain.model.query.InventoryTaskQuery;
import org.flowengine.common.core.domain.R;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** F0-8 盘点三类清单与反写接口。 */
@SaCheckLogin
@RestController("assetInventoryController")
@RequestMapping("/asset/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryAppService service;

    @SaCheckPermission("asset:inventory:list")
    @GetMapping("/task/page")
    public R<PageResult<InventoryTaskVO>> taskPage(@RequestParam(defaultValue = "1") int pageNum,
                                                   @RequestParam(defaultValue = "20") int pageSize,
                                                   @RequestParam(required = false) String keyword,
                                                   @RequestParam(required = false) String status,
                                                   @RequestParam(required = false) String ownerId,
                                                   @RequestParam(required = false) String planNo) {
        return R.ok(service.taskPage(AssetContextFactory.current(), pageNum, pageSize,
                new InventoryTaskQuery(keyword, status,
                        org.flowengine.asset.application.service.AssetIds.parseOptional(ownerId), planNo)));
    }

    @SaCheckPermission("asset:inventory:add")
    @PostMapping("/task")
    public R<InventoryTaskVO> createTask(@RequestBody InventoryTaskDTO dto) {
        return R.ok(service.createTask(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:inventory:list")
    @GetMapping("/task/{id}/lists")
    public R<InventoryListsVO> lists(@PathVariable String id,
                                     @RequestParam(defaultValue = "1") int pageNum,
                                     @RequestParam(defaultValue = "20") int pageSize) {
        return R.ok(service.lists(AssetContextFactory.current(), id, pageNum, pageSize));
    }

    @SaCheckPermission("asset:inventory:writeback")
    @PostMapping("/diff/confirm")
    public R<InventoryTaskVO> diffConfirm(@RequestBody DiffConfirmDTO dto) {
        return R.ok(service.diffConfirm(AssetContextFactory.current(), dto));
    }
}
