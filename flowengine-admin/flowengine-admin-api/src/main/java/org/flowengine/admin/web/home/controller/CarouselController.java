package org.flowengine.admin.web.home.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.CarouselDTO;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 轮播图REST API
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/fe/carousel")
@Tag(name = "轮播图管理", description = "轮播图相关接口")
@SaCheckLogin
public class CarouselController {

    private final HomeDashboardAppService homeDashboardAppService;

    /**
     * 获取轮播图列表
     *
     * @param position 展示位置: home-首页, workgroup-工作组, special-专题页
     */
    @GetMapping("/list")
    @Operation(summary = "获取轮播图列表", description = "获取轮播图列表，支持按位置筛选")
    public R<List<CarouselDTO>> getCarouselList(
            @Parameter(description = "展示位置") @RequestParam(required = false) String position) {
        log.info("获取轮播图列表: position={}", position);
        List<CarouselDTO> carousels = homeDashboardAppService.getCarouselList(position);
        return R.ok(carousels);
    }
}
