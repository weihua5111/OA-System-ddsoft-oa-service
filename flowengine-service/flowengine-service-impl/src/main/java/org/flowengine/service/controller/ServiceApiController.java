package org.flowengine.service.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.service.domain.bo.ServicePlatformBo;
import org.flowengine.service.domain.entity.ServicePlatform;
import org.flowengine.service.service.IServicePlatformService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 服务平台Controller
 *
 * @author 陈伟华
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/service")
@Tag(name = "服务平台接口", description = "服务平台管理接口")
public class ServiceApiController {

    private final IServicePlatformService platformService;

    /**
     * 分页查询服务平台列表
     */
    @GetMapping("/list")
    @SaCheckPermission("service:platform:list")
    @Operation(summary = "查询服务平台列表", description = "分页查询服务平台列表")
    public R<IPage<ServicePlatform>> queryPageList(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") Integer pageSize,
            @Parameter(description = "查询条件") ServicePlatformBo bo) {
        bo.setPageNum(page);
        bo.setPageSize(pageSize);
        IPage<ServicePlatform> result = platformService.queryPageList(bo);
        return R.ok(result);
    }

    /**
     * 获取服务平台详情
     */
    @GetMapping("/{serviceId}")
    @SaCheckPermission("service:platform:query")
    @Operation(summary = "获取服务平台详情", description = "根据ID获取服务平台详情")
    public R<ServicePlatform> queryById(
            @Parameter(description = "服务ID") @PathVariable Long serviceId) {
        ServicePlatform platform = platformService.queryById(serviceId);
        return R.ok(platform);
    }

    /**
     * 新增服务平台
     */
    @PostMapping
    @SaCheckPermission("service:platform:add")
    @Operation(summary = "新增服务平台", description = "创建新的服务平台")
    public R<Long> insert(@Valid @RequestBody ServicePlatformBo bo) {
        Long id = platformService.insertByBo(bo);
        return R.ok(id);
    }

    /**
     * 修改服务平台
     */
    @PutMapping
    @SaCheckPermission("service:platform:edit")
    @Operation(summary = "修改服务平台", description = "修改服务平台信息")
    public R<Boolean> update(@Valid @RequestBody ServicePlatformBo bo) {
        Boolean result = platformService.updateByBo(bo);
        return R.ok(result);
    }

    /**
     * 删除服务平台
     */
    @DeleteMapping("/{serviceId}")
    @SaCheckPermission("service:platform:remove")
    @Operation(summary = "删除服务平台", description = "删除指定的服务平台")
    public R<Boolean> deleteById(
            @Parameter(description = "服务ID") @PathVariable Long serviceId) {
        Boolean result = platformService.deleteById(serviceId);
        return R.ok(result);
    }

    /**
     * 批量删除服务平台
     */
    @DeleteMapping("/batch")
    @SaCheckPermission("service:platform:remove")
    @Operation(summary = "批量删除服务平台", description = "批量删除服务平台")
    public R<Boolean> deleteByIds(
            @Parameter(description = "服务ID列表") @RequestParam List<Long> ids) {
        Boolean result = platformService.deleteByIds(ids);
        return R.ok(result);
    }

    /**
     * 发布服务平台
     */
    @PutMapping("/{serviceId}/publish")
    @SaCheckPermission("service:platform:edit")
    @Operation(summary = "发布服务平台", description = "发布指定的服务平台")
    public R<Boolean> publish(
            @Parameter(description = "服务ID") @PathVariable Long serviceId) {
        Boolean result = platformService.publish(serviceId);
        return R.ok(result);
    }

    /**
     * 获取服务统计
     */
    @GetMapping("/{serviceId}/statistics")
    @SaCheckPermission("service:platform:query")
    @Operation(summary = "获取服务统计", description = "获取服务平台的访问统计信息")
    public R<Map<String, Object>> getStatistics(
            @Parameter(description = "服务ID") @PathVariable Long serviceId) {
        Map<String, Object> stats = platformService.getStatistics(serviceId);
        return R.ok(stats);
    }

    /**
     * 增加浏览量
     */
    @PostMapping("/{serviceId}/views")
    @SaCheckPermission("service:platform:query")
    @Operation(summary = "增加浏览量", description = "增加服务平台的浏览量")
    public R<Void> incrementViews(
            @Parameter(description = "服务ID") @PathVariable Long serviceId) {
        platformService.incrementViews(serviceId);
        return R.ok();
    }
}
