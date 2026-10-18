package org.flowengine.web.carousel;

import cn.dev33.satoken.annotation.SaCheckPermission;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.application.carousel.dto.*;
import org.flowengine.application.carousel.service.CarouselApplicationService;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 20260328-陈伟华-轮播图管理 Controller
 * 提供轮播图管理的 RESTful API 接口
 */
@Slf4j
@RestController("flowEngineCarouselController")
@RequiredArgsConstructor
@RequestMapping("/carousel")
public class CarouselController {

    private final CarouselApplicationService carouselService;

    /**
     * 查询轮播图列表
     * GET /carousel/list
     */
    @GetMapping("/list")
    public R<List<CarouselListVO>> list(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Integer status) {
        try {
            List<CarouselListVO> result = carouselService.findList(name, status);
            return R.ok(result);
        } catch (Exception e) {
            log.error("查询轮播图列表失败", e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }

    /**
     * 查询轮播图详情
     * GET /carousel/detail/{id}
     */
    @GetMapping("/detail/{id}")
    public R<CarouselVO> detail(@PathVariable Long id) {
        try {
            CarouselVO vo = carouselService.getDetail(id);
            if (vo == null) {
                return R.fail("轮播图不存在");
            }
            return R.ok(vo);
        } catch (Exception e) {
            log.error("查询轮播图详情失败", e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }

    /**
     * 新建轮播图
     * POST /carousel/add
     */
    @SaCheckPermission("carousel:manage")
    @PostMapping("/add")
    public R<Map<String, String>> add(@Valid @RequestBody CarouselAddDTO dto) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("无权限：仅管理员可新建轮播图");
            }
            String userId = LoginHelper.getUserIdStr();
            Long id = carouselService.add(dto, userId);
            Map<String, String> result = new HashMap<>();
            result.put("id", String.valueOf(id));
            return R.ok(result);
        } catch (Exception e) {
            log.error("新建轮播图失败", e);
            return R.fail("新建失败：" + e.getMessage());
        }
    }

    /**
     * 更新轮播图
     * PUT /carousel/update
     */
    @SaCheckPermission("carousel:manage")
    @PutMapping("/update")
    public R<Void> update(@Valid @RequestBody CarouselUpdateDTO dto) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("无权限：仅管理员可更新轮播图");
            }
            String userId = LoginHelper.getUserIdStr();
            boolean success = carouselService.update(dto, userId);
            if (!success) {
                return R.fail("轮播图不存在");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("更新轮播图失败", e);
            return R.fail("更新失败：" + e.getMessage());
        }
    }

    /**
     * 删除轮播图
     * DELETE /carousel/delete/{id}
     */
    @SaCheckPermission("carousel:manage")
    @DeleteMapping("/delete/{id}")
    public R<Void> delete(@PathVariable Long id) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("无权限：仅管理员可删除轮播图");
            }
            boolean success = carouselService.deleteById(id);
            if (!success) {
                return R.fail("轮播图不存在");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("删除轮播图失败", e);
            return R.fail("删除失败：" + e.getMessage());
        }
    }

    /**
     * 更新轮播图状态
     * PUT /carousel/status
     */
    @SaCheckPermission("carousel:manage")
    @PutMapping("/status")
    public R<Void> updateStatus(@RequestParam Long id, @RequestParam Integer status) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("无权限：仅管理员可上下架轮播图");
            }
            boolean success = carouselService.updateStatus(id, status);
            if (!success) {
                return R.fail("轮播图不存在");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("更新轮播图状态失败", e);
            return R.fail("更新失败：" + e.getMessage());
        }
    }

    /**
     * 添加图片到轮播图
     * POST /carousel/image/add
     */
    @SaCheckPermission("carousel:manage")
    @PostMapping("/image/add")
    public R<Map<String, String>> addImage(@Valid @RequestBody CarouselImageAddDTO dto) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("无权限：仅管理员可添加轮播图图片");
            }
            String userId = LoginHelper.getUserIdStr();
            Long id = carouselService.addImage(dto, userId);
            Map<String, String> result = new HashMap<>();
            result.put("id", String.valueOf(id));
            return R.ok(result);
        } catch (Exception e) {
            log.error("添加图片失败", e);
            return R.fail("添加失败：" + e.getMessage());
        }
    }

    /**
     * 更新图片信息
     * PUT /carousel/image/update
     */
    @SaCheckPermission("carousel:manage")
    @PutMapping("/image/update")
    public R<Void> updateImage(@Valid @RequestBody CarouselImageUpdateDTO dto) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("无权限：仅管理员可更新轮播图图片");
            }
            String userId = LoginHelper.getUserIdStr();
            boolean success = carouselService.updateImage(dto, userId);
            if (!success) {
                return R.fail("图片不存在");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("更新图片失败", e);
            return R.fail("更新失败：" + e.getMessage());
        }
    }

    /**
     * 删除图片
     * DELETE /carousel/image/delete/{id}
     */
    @SaCheckPermission("carousel:manage")
    @DeleteMapping("/image/delete/{id}")
    public R<Void> deleteImage(@PathVariable Long id) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("无权限：仅管理员可删除轮播图图片");
            }
            boolean success = carouselService.deleteImage(id);
            if (!success) {
                return R.fail("图片不存在");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("删除图片失败", e);
            return R.fail("删除失败：" + e.getMessage());
        }
    }

    /**
     * 批量更新图片排序
     * PUT /carousel/image/sort
     */
    @SaCheckPermission("carousel:manage")
    @PutMapping("/image/sort")
    public R<Void> sortImages(@RequestBody Map<String, Object> params) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("无权限：仅管理员可调整轮播图排序");
            }
            Long carouselId = Long.valueOf(params.get("carouselId").toString());
            Object imageIdsValue = params.get("imageIds");
            if (!(imageIdsValue instanceof List<?> rawImageIds)) {
                return R.fail("图片ID列表不能为空");
            }
            List<Long> imageIds = rawImageIds.stream()
                    .map(String::valueOf)
                    .map(Long::valueOf)
                    .toList();
            boolean success = carouselService.sortImages(carouselId, imageIds);
            return success ? R.ok() : R.fail("轮播图不存在");
        } catch (Exception e) {
            log.error("更新图片排序失败", e);
            return R.fail("更新失败：" + e.getMessage());
        }
    }

    // 图片文件统一由 /admin/file_upload/direct 管理；本控制器只保存统一附件服务返回的 fileHref。
}
