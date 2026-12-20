package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.LabelGenerateDTO;
import org.flowengine.asset.application.service.LabelAppService;
import org.flowengine.asset.application.vo.LabelVO;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 资产标签接口（2 端点）。
 */
@SaCheckLogin
@RestController("assetLabelController")
@RequestMapping("/asset/info/{id}/labels")
@RequiredArgsConstructor
public class LabelController {

    private final LabelAppService labelAppService;

    @SaCheckPermission("asset:info:list")
    @GetMapping
    public R<List<LabelVO>> list(@PathVariable String id) {
        return R.ok(labelAppService.list(AssetContextFactory.current(), id));
    }

    @SaCheckPermission("asset:info:edit")
    @PostMapping
    public R<LabelVO> generate(@PathVariable String id, @RequestBody LabelGenerateDTO dto) {
        return R.ok(labelAppService.generate(AssetContextFactory.current(), id, dto));
    }
}
