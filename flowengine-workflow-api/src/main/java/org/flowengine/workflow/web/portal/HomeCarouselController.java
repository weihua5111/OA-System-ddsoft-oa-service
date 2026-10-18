package org.flowengine.workflow.web.portal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.application.portal.dto.HomeCarouselDTO;
import org.flowengine.workflow.application.portal.service.HomeCarouselApplicationService;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 首页轮播图控制器
 * 提供轮播图的增删改查接口
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/portal/carousel")
@Tag(name = "首页轮播图管理", description = "首页轮播图的增删改查管理")
public class HomeCarouselController {

    private final HomeCarouselApplicationService carouselService;

    /**
     * 获取已启用的轮播图列表（公开接口，用于首页展示）
     */
    @GetMapping("/list")
    @Operation(summary = "获取轮播图列表", description = "获取已启用的轮播图列表，用于首页展示")
    public R<List<HomeCarouselDTO>> getActiveCarousels() {
        List<HomeCarouselDTO> carousels = carouselService.getActiveCarousels();
        return R.ok(carousels);
    }

    /**
     * 获取所有轮播图列表（管理后台使用，包含禁用的）
     */
    @GetMapping("/all")
    @Operation(summary = "获取全部轮播图", description = "获取所有轮播图（含禁用的），用于管理后台")
    public R<List<HomeCarouselDTO>> getAllCarousels() {
        List<HomeCarouselDTO> carousels = carouselService.getAllCarousels();
        return R.ok(carousels);
    }

    /**
     * 获取轮播图详情
     */
    @GetMapping("/{id}")
    @Operation(summary = "获取轮播图详情", description = "根据ID获取轮播图详细信息")
    public R<HomeCarouselDTO> getCarouselById(
            @Parameter(description = "轮播图ID") @PathVariable Long id) {
        HomeCarouselDTO carousel = carouselService.getCarouselById(id);
        return R.ok(carousel);
    }

    /**
     * 创建轮播图
     */
    @PostMapping
    @Operation(summary = "创建轮播图", description = "创建一个新的轮播图配置")
    public R<Long> createCarousel(
            @Parameter(description = "轮播图信息") @RequestBody HomeCarouselDTO dto) {
        // 20261017-R2B(R2-058)：门户轮播内容发布属管理动作，portal:carousel:manage 未注册，内联管理员守卫
        assertCarouselAdmin();
        Long id = carouselService.createCarousel(dto, currentOperator());
        return R.ok(id);
    }

    /**
     * 更新轮播图
     */
    @PutMapping("/{id}")
    @Operation(summary = "更新轮播图", description = "更新指定轮播图的信息")
    public R<Void> updateCarousel(
            @Parameter(description = "轮播图ID") @PathVariable Long id,
            @Parameter(description = "轮播图信息") @RequestBody HomeCarouselDTO dto) {
        // 20261017-R2B(R2-058)：篡改轮播内容属管理动作，内联管理员守卫
        assertCarouselAdmin();
        carouselService.updateCarousel(id, dto, currentOperator());
        return R.ok();
    }

    /**
     * 删除轮播图
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除轮播图", description = "删除指定轮播图（逻辑删除）")
    public R<Void> deleteCarousel(
            @Parameter(description = "轮播图ID") @PathVariable Long id) {
        // 20261017-R2B(R2-058)：删除轮播内容属管理动作，内联管理员守卫
        assertCarouselAdmin();
        carouselService.deleteCarousel(id, currentOperator());
        return R.ok();
    }

    /**
     * 切换轮播图显示状态
     */
    @PutMapping("/{id}/toggle")
    @Operation(summary = "切换显示状态", description = "切换轮播图的显示/隐藏状态")
    public R<Void> toggleStatus(
            @Parameter(description = "轮播图ID") @PathVariable Long id) {
        // 20261017-R2B(R2-058)：启停轮播内容属管理动作，内联管理员守卫
        assertCarouselAdmin();
        carouselService.toggleStatus(id, currentOperator());
        return R.ok();
    }

    /**
     * 取当前登录用户名，未登录时回退 system
     * 开发时间：2026-09-11
     * 作者：chenweihua
     */
    private String currentOperator() {
        String username = SecurityUtils.getUsername();
        if (username != null && !username.isBlank()) {
            return username;
        }
        Object loginId = SecurityUtils.getLoginId();
        return loginId != null ? loginId.toString() : "system";
    }

    /**
     * 20261017-R2B(R2-058)：门户轮播内容管理，portal:carousel:manage 未注册，内联管理员守卫。
     */
    private void assertCarouselAdmin() {
        if (!SecurityUtils.isAdmin()) {
            throw new org.flowengine.workflow.domain.service.WorkflowBusinessException(403, "无权限管理首页轮播内容，请联系管理员");
        }
    }
}
