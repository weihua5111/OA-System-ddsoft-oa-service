package org.flowengine.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.domain.bo.SysDesignProjectBo;
import org.flowengine.system.domain.vo.SysDesignProjectVo;
import org.flowengine.system.service.ISysDesignProjectService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 20260821-陈伟华-AI 设计项目控制器
 * 对接 /ai-project 新建项目页与设计编辑器 /design/editor/:projectId 的数据隔离。
 */
@Slf4j
@Validated
@RequiredArgsConstructor
@Tag(description = "DesignProjectController", name = "AI设计项目管理")
@RestController
@RequestMapping("/design/project")
public class DesignProjectController {

    private final ISysDesignProjectService projectService;

    @Operation(summary = "新建项目")
    @PostMapping
    @SaCheckLogin
    public R<SysDesignProjectVo> create(@Valid @RequestBody SysDesignProjectBo bo) {
        return projectService.create(bo);
    }

    @Operation(summary = "更新项目")
    @PutMapping
    @SaCheckLogin
    public R<SysDesignProjectVo> update(@Valid @RequestBody SysDesignProjectBo bo) {
        return projectService.update(bo);
    }

    @Operation(summary = "删除项目")
    @DeleteMapping("/{id}")
    @SaCheckLogin
    public R<Void> delete(@Parameter(description = "项目ID") @PathVariable String id) {
        return projectService.delete(id);
    }

    @Operation(summary = "获取项目详情")
    @GetMapping("/{id}")
    @SaCheckLogin
    public R<SysDesignProjectVo> getById(@Parameter(description = "项目ID") @PathVariable String id) {
        return projectService.getById(id);
    }

    @Operation(summary = "获取我的项目列表")
    @GetMapping("/list")
    @SaCheckLogin
    public R<List<SysDesignProjectVo>> list() {
        return projectService.list();
    }
}