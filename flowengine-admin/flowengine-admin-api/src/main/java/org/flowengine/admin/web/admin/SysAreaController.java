package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.service.SysAreaService;
import org.flowengine.admin.domain.entity.SysAreaEntity;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 系统区域控制器
 * 高性能设计：
 * 1. 分层明确，无业务逻辑
 * 2. 统一响应格式 R<T>
 * 3. 支持树形结构返回
 */
@Slf4j
@Validated
@RestController("feSysAreaController")
@RequestMapping("/fe/system/area")
@RequiredArgsConstructor
public class SysAreaController {

    private final SysAreaService areaService;

    // ==================== 查询操作 ====================

    /**
     * 获取区域树
     */
    @SaCheckPermission("system:area:list")
    @GetMapping("/tree")
    public R<List<SysAreaEntity>> getAreaTree() {
        return R.ok(areaService.getAreaTree());
    }

    /**
     * 获取所有区域列表
     */
    @SaCheckPermission("system:area:list")
    @GetMapping("/list")
    public R<List<SysAreaEntity>> getAllAreas() {
        return R.ok(areaService.getAllAreas());
    }

    /**
     * 根据父ID获取子区域
     */
    @SaCheckPermission("system:area:list")
    @GetMapping("/children/{parentId}")
    public R<List<SysAreaEntity>> getAreasByParentId(@PathVariable Long parentId) {
        return R.ok(areaService.getAreasByParentId(parentId));
    }

    /**
     * 根据ID获取区域详情
     */
    @SaCheckPermission("system:area:query")
    @GetMapping("/{areaId}")
    public R<SysAreaEntity> getAreaById(@PathVariable Long areaId) {
        return R.ok(areaService.getAreaById(areaId));
    }

    /**
     * 根据编码获取区域
     */
    @SaCheckPermission("system:area:query")
    @GetMapping("/code/{areaCode}")
    public R<SysAreaEntity> getAreaByCode(@PathVariable String areaCode) {
        return R.ok(areaService.getAreaByCode(areaCode));
    }

    /**
     * 分页查询区域
     */
    @SaCheckPermission("system:area:list")
    @GetMapping("/page")
    public R<IPage<SysAreaEntity>> getAreaPage(
            @RequestParam(defaultValue = "1") Long pageNum,
            @RequestParam(defaultValue = "10") Long pageSize,
            @RequestParam(required = false) String areaName,
            @RequestParam(required = false) String areaType,
            @RequestParam(required = false) String status) {
        Page<SysAreaEntity> page = new Page<>(pageNum, pageSize);
        return R.ok(areaService.getAreaPage(page, areaName, areaType, status));
    }

    // ==================== 新增操作 ====================

    /**
     * 新增区域
     */
    @SaCheckPermission("system:area:add")
    @PostMapping
    public R<Void> addArea(@Validated @RequestBody SysAreaEntity area) {
        if (!areaService.checkAreaNameUnique(area.getParentId(), area.getAreaName(), 0L)) {
            return R.fail("新增区域'" + area.getAreaName() + "'失败，区域名称已存在");
        }
        return toAjax(areaService.addArea(area));
    }

    /**
     * 批量新增区域
     */
    @SaCheckPermission("system:area:add")
    @PostMapping("/batch")
    public R<Void> addAreas(@Validated @RequestBody List<SysAreaEntity> areas) {
        return toAjax(areaService.addAreas(areas));
    }

    // ==================== 更新操作 ====================

    /**
     * 更新区域
     */
    @SaCheckPermission("system:area:edit")
    @PutMapping
    public R<Void> updateArea(@Validated @RequestBody SysAreaEntity area) {
        if (!areaService.checkAreaNameUnique(area.getParentId(), area.getAreaName(), area.getAreaId())) {
            return R.fail("修改区域'" + area.getAreaName() + "'失败，区域名称已存在");
        }
        return toAjax(areaService.updateArea(area));
    }

    /**
     * 修改区域状态
     */
    @SaCheckPermission("system:area:edit")
    @PutMapping("/status/{areaId}")
    public R<Void> changeStatus(@PathVariable Long areaId, @RequestParam String status) {
        return toAjax(areaService.changeStatus(areaId, status));
    }

    // ==================== 删除操作 ====================

    /**
     * 删除区域
     */
    @SaCheckPermission("system:area:remove")
    @DeleteMapping("/{areaId}")
    public R<Void> deleteArea(@PathVariable Long areaId) {
        try {
            return toAjax(areaService.deleteArea(areaId));
        } catch (RuntimeException e) {
            return R.fail(e.getMessage());
        }
    }

    /**
     * 批量删除区域
     */
    @SaCheckPermission("system:area:remove")
    @DeleteMapping("/batch")
    public R<Void> deleteAreas(@RequestBody List<Long> areaIds) {
        return toAjax(areaService.deleteAreas(areaIds));
    }

    // ==================== 校验操作 ====================

    /**
     * 检查区域名称唯一性
     */
    @SaCheckPermission("system:area:list")
    @GetMapping("/checkAreaNameUnique")
    public R<Boolean> checkAreaNameUnique(
            @RequestParam Long parentId,
            @RequestParam String areaName,
            @RequestParam(required = false) Long excludeAreaId) {
        return R.ok(areaService.checkAreaNameUnique(parentId, areaName, excludeAreaId != null ? excludeAreaId : 0L));
    }

    // ==================== 辅助方法 ====================

    /**
     * 统一响应转换
     */
    private R<Void> toAjax(boolean result) {
        return result ? R.ok("success") : R.fail("operation failed");
    }
}
