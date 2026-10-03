package org.flowengine.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.domain.bo.SysDesignPageBo;
import org.flowengine.system.domain.bo.SysDesignPageVersionBo;
import org.flowengine.system.domain.vo.SysDesignPageVo;
import org.flowengine.system.domain.vo.SysDesignPageVersionVo;
import org.flowengine.system.service.ISysDesignPageService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 20260326-陈伟华-设计页面控制器
 */
@Slf4j
@Validated
@RequiredArgsConstructor
@Tag(description = "DesignPageController", name = "设计页面管理")
@RestController
@RequestMapping("/design/page")
public class DesignPageController {

    private final ISysDesignPageService designPageService;

    @Operation(summary = "保存设计页面")
    @PostMapping
    @SaCheckLogin
    public R<SysDesignPageVo> save(@Validated @RequestBody SysDesignPageBo bo) {
        return designPageService.save(bo);
    }

    @Operation(summary = "获取页面详情")
    @GetMapping("/{id}")
    @SaCheckLogin
    public R<SysDesignPageVo> getById(@Parameter(description = "页面ID") @PathVariable String id) {
        return designPageService.getById(id);
    }

    @Operation(summary = "删除页面")
    @DeleteMapping("/{id}")
    @SaCheckLogin
    public R<Void> delete(@Parameter(description = "页面ID") @PathVariable String id) {
        return designPageService.deleteById(id);
    }

    @Operation(summary = "保存页面版本快照")
    @PostMapping("/version")
    @SaCheckLogin
    public R<SysDesignPageVersionVo> saveVersion(@Validated @RequestBody SysDesignPageVersionBo bo) {
        return designPageService.saveVersion(bo);
    }

    @Operation(summary = "获取页面版本列表")
    @GetMapping("/{pageId}/versions")
    @SaCheckLogin
    public R<List<SysDesignPageVersionVo>> getVersions(
            @Parameter(description = "页面ID") @PathVariable String pageId) {
        return designPageService.getVersionsByPageId(pageId);
    }

    @Operation(summary = "删除页面版本")
    @DeleteMapping("/{pageId}/version/{versionId}")
    @SaCheckLogin
    public R<Void> deleteVersion(
            @Parameter(description = "页面ID") @PathVariable String pageId,
            @Parameter(description = "版本ID") @PathVariable String versionId) {
        return designPageService.deleteVersion(pageId, versionId);
    }
}
