package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.ModelSaveDTO;
import org.flowengine.asset.application.service.ModelAppService;
import org.flowengine.asset.application.vo.ModelVO;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 型号接口（2 端点）。
 */
@SaCheckLogin
@RestController("assetModelController")
@RequestMapping("/asset/model")
@RequiredArgsConstructor
public class ModelController {

    private final ModelAppService modelAppService;

    @SaCheckPermission("asset:model:list")
    @GetMapping("/list")
    public R<List<ModelVO>> list(@RequestParam(required = false) String brandId,
                                 @RequestParam(required = false) String keyword) {
        return R.ok(modelAppService.list(AssetContextFactory.current(), brandId, keyword));
    }

    @SaCheckPermission("asset:model:add")
    @PostMapping
    public R<ModelVO> add(@RequestBody ModelSaveDTO dto) {
        return R.ok(modelAppService.add(AssetContextFactory.current(), dto));
    }
}
