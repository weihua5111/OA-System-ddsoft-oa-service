package org.flowengine.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.domain.bo.SysDesignTemplateBo;
import org.flowengine.system.domain.bo.SysDesignTemplateCollectBo;
import org.flowengine.system.domain.vo.SysDesignTemplateVo;
import org.flowengine.system.service.ISysDesignTemplateService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 20260326-陈伟华-设计模板兼容控制器（适配 srjeeping 前端 API 路径）
 */
@Slf4j
@RequiredArgsConstructor
@Tag(description = "DesignTemplateApiController", name = "设计器模板兼容API")
@RestController
@RequestMapping("/api/design/template")
public class DesignTemplateApiController {

    private final ISysDesignTemplateService templateService;

    @Operation(summary = "保存模板", description = "兼容oa-jees…系统旧路径")
    // 模板 data 是完整设计 JSON，含事件脚本；公开模板会被他人套用，收口到授权角色
    @SaCheckPermission("system:designTemplate:edit")
    @PostMapping("/save")
    @SaCheckLogin
    public R<SysDesignTemplateVo> save(@RequestBody cn.hutool.json.JSONObject data) {
        SysDesignTemplateBo bo = new SysDesignTemplateBo();
        bo.setId(data.getStr("id"));
        bo.setName(data.getStr("name"));
        bo.setDescription(data.getStr("description"));
        bo.setPreview(data.getStr("preview"));
        bo.setData(data.getStr("data"));
        bo.setIsPublic(data.getStr("isPublic", "0"));
        bo.setCategory(data.getStr("category"));
        bo.setExtraJson(data.getStr("extraJson"));
        bo.setSort(data.getInt("sort", 0));
        return templateService.save(bo);
    }

    @Operation(summary = "获取我的模板列表", description = "兼容oa-jees…系统旧路径")
    @GetMapping("/list")
    @SaCheckLogin
    public R<List<SysDesignTemplateVo>> list() {
        return templateService.getMyTemplates();
    }

    @Operation(summary = "获取公开模板列表", description = "兼容oa-jees…系统旧路径")
    @GetMapping("/public")
    @SaCheckLogin
    public R<List<SysDesignTemplateVo>> publicList() {
        return templateService.getPublicTemplates();
    }

    @Operation(summary = "获取模板详情", description = "兼容oa-jees…系统旧路径")
    @GetMapping("/get")
    @SaCheckLogin
    public R<SysDesignTemplateVo> get(@Parameter(description = "模板ID") @RequestParam String id) {
        return templateService.getById(id);
    }

    @Operation(summary = "删除模板", description = "兼容oa-jees…系统旧路径")
    @SaCheckPermission("system:designTemplate:remove")
    @PostMapping("/delete")
    @SaCheckLogin
    public R<Void> delete(@Parameter(description = "模板ID") @RequestParam String id) {
        return templateService.deleteById(id);
    }

    @Operation(summary = "收藏/取消收藏模板", description = "兼容oa-jees…系统旧路径")
    @PostMapping("/collect")
    @SaCheckLogin
    public R<Void> collect(@Parameter(description = "模板ID") @RequestParam String id,
                           @Parameter(description = "是否收藏") @RequestParam String collected) {
        SysDesignTemplateCollectBo bo = new SysDesignTemplateCollectBo();
        bo.setTemplateId(id);
        bo.setCollected("true".equalsIgnoreCase(collected));
        return templateService.toggleCollect(bo);
    }

    @Operation(summary = "获取收藏列表", description = "兼容oa-jees…系统旧路径")
    @GetMapping("/collected")
    @SaCheckLogin
    public R<List<SysDesignTemplateVo>> collected() {
        return templateService.getCollectedTemplates();
    }
}
