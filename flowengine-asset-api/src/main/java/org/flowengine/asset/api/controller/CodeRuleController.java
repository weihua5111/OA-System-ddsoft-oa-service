package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.CodeRuleSaveDTO;
import org.flowengine.asset.application.service.CodeRuleAppService;
import org.flowengine.asset.application.vo.CodePreviewVO;
import org.flowengine.asset.application.vo.CodeRuleVO;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 编码规则接口（3 端点）。
 */
@SaCheckLogin
@RestController("assetCodeRuleController")
@RequestMapping("/asset/code-rule")
@RequiredArgsConstructor
public class CodeRuleController {

    private final CodeRuleAppService codeRuleAppService;

    @SaCheckPermission("asset:codeRule:list")
    @GetMapping
    public R<CodeRuleVO> get() {
        return R.ok(codeRuleAppService.get(AssetContextFactory.current()));
    }

    @SaCheckPermission("asset:codeRule:edit")
    @PutMapping
    public R<CodeRuleVO> save(@RequestBody CodeRuleSaveDTO dto) {
        return R.ok(codeRuleAppService.save(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:codeRule:list")
    @GetMapping("/preview")
    public R<CodePreviewVO> preview() {
        return R.ok(codeRuleAppService.preview(AssetContextFactory.current()));
    }
}
