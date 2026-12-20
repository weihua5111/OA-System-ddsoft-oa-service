package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.SparePartSaveDTO;
import org.flowengine.asset.application.service.SparePartAppService;
import org.flowengine.asset.application.vo.SparePartVO;
import org.flowengine.asset.application.vo.SpareTxnVO;
import org.flowengine.asset.domain.model.query.SparePartQuery;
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

/**
 * 备件主数据与出入库流水接口（4 端点）。
 */
@SaCheckLogin
@RestController("assetSparePartController")
@RequestMapping("/asset/spare")
@RequiredArgsConstructor
public class SparePartController {

    private final SparePartAppService sparePartAppService;

    @SaCheckPermission("asset:spare:list")
    @GetMapping("/page")
    public R<PageResult<SparePartVO>> page(@RequestParam(defaultValue = "1") int pageNum,
                                           @RequestParam(defaultValue = "20") int pageSize,
                                           @RequestParam(required = false) String keyword,
                                           @RequestParam(required = false) String category,
                                           @RequestParam(required = false) String abc) {
        return R.ok(sparePartAppService.page(AssetContextFactory.current(), pageNum, pageSize,
                new SparePartQuery(keyword, category, abc)));
    }

    @SaCheckPermission("asset:spare:add")
    @PostMapping
    public R<SparePartVO> add(@RequestBody SparePartSaveDTO dto) {
        return R.ok(sparePartAppService.create(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:spare:edit")
    @PutMapping("/{id}")
    public R<SparePartVO> update(@PathVariable String id, @RequestBody SparePartSaveDTO dto) {
        return R.ok(sparePartAppService.update(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:spare:list")
    @GetMapping("/{id}/txns")
    public R<List<SpareTxnVO>> txns(@PathVariable String id) {
        return R.ok(sparePartAppService.txns(AssetContextFactory.current(), id));
    }
}
