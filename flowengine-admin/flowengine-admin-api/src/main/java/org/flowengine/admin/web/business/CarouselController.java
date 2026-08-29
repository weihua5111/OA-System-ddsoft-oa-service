package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.CarouselService;
import org.flowengine.admin.application.dto.CarouselPageDTO;
import org.flowengine.admin.application.dto.CarouselSaveDTO;
import org.flowengine.admin.application.vo.PageVO;
import org.flowengine.admin.domain.model.business.entity.CarouselEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 轮播图管理控制器
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feCarouselController")
@RequiredArgsConstructor
@Tag(name = "轮播图管理", description = "轮播图管理相关接口")
@RequestMapping("/fe/admin/carousel")
public class CarouselController {

    private final CarouselService carouselService;

    // ==================== 查询接口 ====================

    @Operation(summary = "轮播图分页列表")
    @SaCheckLogin
    @PostMapping("/list")
    public R<PageVO<CarouselEntity>> list(@RequestBody CarouselPageDTO dto) {
        return R.ok(carouselService.page(dto));
    }

    @Operation(summary = "获取所有轮播图(不分页)")
    @SaCheckLogin
    @GetMapping("/all")
    public R<List<CarouselEntity>> listAll() {
        return R.ok(carouselService.listAll());
    }

    @Operation(summary = "获取已启用的轮播图列表")
    @SaCheckLogin
    @GetMapping("/enabled")
    public R<List<CarouselEntity>> listEnabled() {
        return R.ok(carouselService.listEnabled());
    }

    @Operation(summary = "根据类型获取轮播图列表")
    @SaCheckLogin
    @GetMapping("/type/{type}")
    public R<List<CarouselEntity>> listByType(@PathVariable String type) {
        return R.ok(carouselService.listByType(type));
    }

    @Operation(summary = "根据类型获取已启用的轮播图列表")
    @SaCheckLogin
    @GetMapping("/type/{type}/enabled")
    public R<List<CarouselEntity>> listEnabledByType(@PathVariable String type) {
        return R.ok(carouselService.listEnabledByType(type));
    }

    @Operation(summary = "获取轮播图详情")
    @SaCheckLogin
    @GetMapping("/{id}")
    public R<CarouselEntity> getById(@PathVariable Long id) {
        return R.ok(carouselService.getById(id));
    }

    // ==================== 保存接口 ====================

    @Operation(summary = "创建轮播图")
    @SaCheckPermission("system:carousel:add")
    @PostMapping
    public R<Long> create(@Validated @RequestBody CarouselSaveDTO dto) {
        CarouselEntity entity = dto.toEntity();
        carouselService.saveCarousel(entity);
        return R.ok(entity.getId());
    }

    @Operation(summary = "更新轮播图")
    @SaCheckPermission("system:carousel:edit")
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable Long id, @Validated @RequestBody CarouselSaveDTO dto) {
        dto.setId(id);
        carouselService.saveCarousel(dto);
        return R.ok();
    }

    // ==================== 删除接口 ====================

    @Operation(summary = "删除轮播图")
    @SaCheckPermission("system:carousel:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return toAjax(carouselService.deleteCarousel(id));
    }

    @Operation(summary = "批量删除轮播图")
    @SaCheckPermission("system:carousel:remove")
    @DeleteMapping("/batch")
    public R<Void> deleteBatch(@RequestBody List<Long> ids) {
        return toAjax(carouselService.deleteBatch(ids));
    }

    // ==================== 状态操作接口 ====================

    @Operation(summary = "启用轮播图")
    @SaCheckPermission("system:carousel:edit")
    @PostMapping("/{id}/enable")
    public R<Void> enable(@PathVariable Long id) {
        return toAjax(carouselService.enable(id));
    }

    @Operation(summary = "禁用轮播图")
    @SaCheckPermission("system:carousel:edit")
    @PostMapping("/{id}/disable")
    public R<Void> disable(@PathVariable Long id) {
        return toAjax(carouselService.disable(id));
    }

    @Operation(summary = "切换轮播图状态")
    @SaCheckPermission("system:carousel:edit")
    @PatchMapping("/{id}/toggle")
    public R<Void> toggleStatus(@PathVariable Long id) {
        return toAjax(carouselService.toggleStatus(id));
    }

    // ==================== 排序操作接口 ====================

    @Operation(summary = "更新单个排序")
    @SaCheckPermission("system:carousel:edit")
    @PutMapping("/{id}/sort")
    public R<Void> updateSort(
            @PathVariable Long id,
            @Parameter(description = "排序值") @RequestParam Integer sort) {
        return toAjax(carouselService.updateSort(id, sort));
    }

    @Operation(summary = "批量更新排序")
    @SaCheckPermission("system:carousel:edit")
    @PutMapping("/batch/sort")
    public R<Void> batchUpdateSort(@RequestBody List<Long> ids) {
        return toAjax(carouselService.batchUpdateSort(ids));
    }

    // ==================== 导入导出接口 ====================

    @Operation(summary = "导出轮播图")
    @SaCheckLogin
    @GetMapping("/export/{id}")
    public R<CarouselEntity> export(@PathVariable Long id) {
        return R.ok(carouselService.export(id));
    }

    @Operation(summary = "导出轮播图列表")
    @SaCheckLogin
    @GetMapping("/export")
    public R<List<CarouselEntity>> exportAll() {
        return R.ok(carouselService.listAll());
    }

    @Operation(summary = "导入轮播图")
    @SaCheckPermission("system:carousel:import")
    @PostMapping("/import")
    public R<Void> importData(@RequestBody CarouselEntity carousel) {
        CarouselEntity result = carouselService.importCarousel(carousel);
        if (result != null) {
            return R.ok();
        }
        return R.fail("导入失败");
    }

    // ==================== 图片上传接口 ====================

    @Operation(summary = "上传轮播图片")
    @SaCheckPermission("system:carousel:edit")
    @PostMapping("/upload")
    public R<List<String>> uploadImage(@RequestParam("file") MultipartFile file) {
        // TODO: 实现图片上传逻辑，返回图片URL
        // 这里可以集成 MinIO 或其他文件存储服务
        // 目前返回空实现，实际使用时需要配置文件存储
        log.info("上传轮播图片: {}", file.getOriginalFilename());
        return R.ok(List.of());
    }

    // ==================== 辅助方法 ====================

    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }
}
