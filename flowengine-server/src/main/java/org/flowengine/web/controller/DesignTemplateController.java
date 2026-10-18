package org.flowengine.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.system.domain.bo.SysDesignTemplateBo;
import org.flowengine.system.domain.bo.SysDesignTemplateCollectBo;
import org.flowengine.system.domain.vo.SysDesignTemplateCategoryVo;
import org.flowengine.system.domain.vo.SysDesignTemplateVo;
import org.flowengine.system.domain.vo.PageResultVo;
import org.flowengine.system.service.ISysDesignTemplateService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 20260326-陈伟华-设计模板控制器
 * 对接 ruoyi-plus-soybean 新前端
 */
@Slf4j
@Validated
@RequiredArgsConstructor
@Tag(description = "DesignTemplateController", name = "设计模板管理")
@RestController
@RequestMapping("/designTemplate")
public class DesignTemplateController {

    private final ISysDesignTemplateService templateService;

    /**
     * R2-E 修复：模板写/删前校验归属——仅创建本人或管理员可改/删；读取仅放行本人或公开模板。
     */
    private boolean isOwnerOrAdmin(SysDesignTemplateVo vo) {
        if (vo == null) {
            return false;
        }
        return LoginHelper.isAdmin()
            || (vo.getUserId() != null && vo.getUserId().equals(LoginHelper.getUserId()));
    }

    @Operation(summary = "保存模板")
    @PostMapping
    @SaCheckLogin
    public R<SysDesignTemplateVo> save(@RequestBody SysDesignTemplateBo bo) {
        // 更新已有模板前校验归属，禁止按 id 改他人私有模板
        if (bo.getId() != null) {
            R<SysDesignTemplateVo> existing = templateService.getById(bo.getId());
            if (!isOwnerOrAdmin(existing.getData())) {
                return R.fail("无权修改该模板");
            }
        }
        if (bo.getTemplateName() != null && bo.getName() == null) {
            bo.setName(bo.getTemplateName());
        }
        if (bo.getPreviewImages() != null && bo.getPreview() == null) {
            bo.setPreview(bo.getPreviewImages());
        }
        if (bo.getTemplateData() != null && bo.getData() == null) {
            bo.setData(bo.getTemplateData());
        }
        return templateService.save(bo);
    }

    @Operation(summary = "获取模板详情")
    @GetMapping("/{id}")
    @SaCheckLogin
    public R<SysDesignTemplateVo> getById(@Parameter(description = "模板ID") @PathVariable String id) {
        R<SysDesignTemplateVo> resp = templateService.getById(id);
        SysDesignTemplateVo vo = resp.getData();
        boolean allowed = isOwnerOrAdmin(vo) || "1".equals(vo.getIsPublic());
        if (!allowed) {
            return R.fail("无权访问该模板");
        }
        return resp;
    }

    @Operation(summary = "删除模板")
    @DeleteMapping("/{id}")
    @SaCheckLogin
    public R<Void> delete(@Parameter(description = "模板ID") @PathVariable String id) {
        R<SysDesignTemplateVo> existing = templateService.getById(id);
        if (!isOwnerOrAdmin(existing.getData())) {
            return R.fail("无权删除该模板");
        }
        return templateService.deleteById(id);
    }

    @Operation(summary = "获取我的模板列表")
    @GetMapping("/list")
    @SaCheckLogin
    public R<List<SysDesignTemplateVo>> getMyTemplates() {
        return templateService.getMyTemplates();
    }

    @Operation(summary = "获取公开模板列表")
    @GetMapping("/public")
    @SaCheckLogin
    public R<List<SysDesignTemplateVo>> getPublicTemplates() {
        return templateService.getPublicTemplates();
    }

    @Operation(summary = "收藏/取消收藏模板")
    @PostMapping("/collect")
    @SaCheckLogin
    public R<Void> collect(
            @Parameter(description = "模板ID") @RequestParam String id,
            @Parameter(description = "是否收藏") @RequestParam Boolean isCollect) {
        SysDesignTemplateCollectBo bo = new SysDesignTemplateCollectBo();
        bo.setTemplateId(id);
        bo.setCollected(isCollect);
        return templateService.toggleCollect(bo);
    }

    @Operation(summary = "收藏/取消收藏模板（RESTful风格）")
    @PostMapping("/{id}/favorite")
    @SaCheckLogin
    public R<Void> toggleFavorite(
            @Parameter(description = "模板ID") @PathVariable String id,
            @Parameter(description = "是否收藏") @RequestParam(required = false) Boolean isCollect) {
        // 如果没有传isCollect参数，切换收藏状态
        Boolean collected = isCollect != null ? isCollect : null;
        SysDesignTemplateCollectBo bo = new SysDesignTemplateCollectBo();
        bo.setTemplateId(id);
        bo.setCollected(collected);
        bo.setToggleMode(true);
        return templateService.toggleCollect(bo);
    }

    @Operation(summary = "获取收藏的模板列表")
    @GetMapping("/collected")
    @SaCheckLogin
    public R<List<SysDesignTemplateVo>> getCollectedTemplates() {
        return templateService.getCollectedTemplates();
    }

    @Operation(summary = "获取模板分类列表")
    @GetMapping("/categories")
    @SaCheckLogin
    public R<List<SysDesignTemplateCategoryVo>> getCategories() {
        return templateService.getCategories();
    }

    @Operation(summary = "分页查询模板")
    @PostMapping("/page")
    @SaCheckLogin
    public R<PageResultVo<SysDesignTemplateVo>> queryPage(@RequestBody SysDesignTemplateBo bo) {
        return templateService.queryPage(bo);
    }

    @Operation(summary = "使用模板")
    @PostMapping("/{id}/use")
    @SaCheckLogin
    public R<SysDesignTemplateVo> useTemplate(@Parameter(description = "模板ID") @PathVariable String id) {
        return templateService.useTemplate(id);
    }
}
