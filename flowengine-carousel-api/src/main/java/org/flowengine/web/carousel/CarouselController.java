package org.flowengine.web.carousel;

import cn.dev33.satoken.annotation.SaCheckPermission;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.carousel.dto.*;
import org.flowengine.application.carousel.port.CarouselActionPort;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 轮播图管理 Controller
 * 提供轮播图管理的 RESTful API 接口
 *
 * <p>双轨同源（PORTAL-CAROUSEL）：读写全部委托 {@link CarouselActionPort}
 * （与 Action Gateway 的 carousel.* Action 共用同一领域端口与确定性应用服务），
 * 保持原 URL、权限注解、DTO 与返回体兼容。
 *
 * 写端点统一由 carousel:manage 权限码授权。原先叠加的「仅超管」硬守卫与权限码
 * 双重校验冲突：已获授权的内容管理员仍会被业务层拒绝，授权数据形同虚设；
 * 门户轮播页对登录用户可见，写权限由角色管理收口即可。
 */
@Slf4j
@RestController("flowEngineCarouselController")
@RequiredArgsConstructor
@RequestMapping("/carousel")
public class CarouselController {

    private final CarouselActionPort carouselActionPort;

    /**
     * 文件"业务确认"标记端口（可选注入）。
     * 由 flowengine-filemanager-application 实现；不直接依赖它以免循环依赖，
     * 单模块启动时没有该 Bean 也只跳过临时态确认。
     */
    private final ObjectProvider<org.flowengine.common.core.file.FileReferenceMarker> fileReferenceMarker;

    /** 轮播图目录由静态映射对外可读，后缀收口到图片类型，避免脚本文件同域执行。 */
    private static final Set<String> ALLOWED_IMAGE_SUFFIXES =
            Set.of("png", "jpg", "jpeg", "gif", "webp", "bmp");

    /**
     * 查询轮播图列表
     * GET /carousel/list
     */
    @GetMapping("/list")
    public R<List<CarouselListVO>> list(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Integer status) {
        try {
            return R.ok(items(carouselActionPort.list(name, status)));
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
            Map<String, Object> result = carouselActionPort.detail(id);
            Object item = result == null ? null : result.get("item");
            if (!(item instanceof CarouselVO vo)) {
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
            Map<String, Object> result = carouselActionPort.create(dto, null, false);
            Map<String, String> out = new HashMap<>();
            out.put("id", String.valueOf(result.get("id")));
            return R.ok(out);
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
            Map<String, Object> result = carouselActionPort.update(dto, null, false);
            if (!Boolean.TRUE.equals(result.get("updated"))) {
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
            Map<String, Object> result = carouselActionPort.delete(id, null, false);
            if (!Boolean.TRUE.equals(result.get("deleted"))) {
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
            Map<String, Object> result = carouselActionPort.updateStatus(id, status, null, false);
            if (!Boolean.TRUE.equals(result.get("updated"))) {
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
            Map<String, Object> result = carouselActionPort.addImage(dto, null, false);
            Map<String, String> out = new HashMap<>();
            out.put("id", String.valueOf(result.get("id")));
            return R.ok(out);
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
            Map<String, Object> result = carouselActionPort.updateImage(dto, null, false);
            if (!Boolean.TRUE.equals(result.get("updated"))) {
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
            Map<String, Object> result = carouselActionPort.deleteImage(id, null, false);
            if (!Boolean.TRUE.equals(result.get("deleted"))) {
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
            Long carouselId = Long.valueOf(params.get("carouselId").toString());
            Object imageIdsValue = params.get("imageIds");
            if (!(imageIdsValue instanceof List<?> rawImageIds)) {
                return R.fail("图片ID列表不能为空");
            }
            List<Long> imageIds = rawImageIds.stream()
                    .map(String::valueOf)
                    .map(Long::valueOf)
                    .toList();
            Map<String, Object> result = carouselActionPort.sortImages(carouselId, imageIds, null, false);
            return Boolean.TRUE.equals(result.get("sorted")) ? R.ok() : R.fail("轮播图不存在");
        } catch (Exception e) {
            log.error("更新图片排序失败", e);
            return R.fail("更新失败：" + e.getMessage());
        }
    }

    /**
     * 登记轮播图图片（接收统一上传入口返回的 fileHref）
     * POST /carousel/image/upload
     *
     * <p>字节流已由 /admin/file_upload/direct?type=carousel 上传，这里只校验 href 合法性与
     * 图片后缀，并把文件从临时态转为已确认，避免被 72h 回收任务误删。</p>
     */
    @SaCheckPermission("carousel:manage")
    @PostMapping("/image/upload")
    public R<String> uploadImage(@RequestParam Long carouselId, @RequestParam String fileHref) {
        try {
            String href = FileStorageUtils.requireValidHref(fileHref, FileStorageUtils.MODULE_CAROUSEL);
            String suffix = href.substring(href.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
            if (!ALLOWED_IMAGE_SUFFIXES.contains(suffix)) {
                log.warn("[轮播图登记] 非图片后缀被拒绝: href={}", href);
                return R.fail("仅支持 png / jpg / jpeg / gif / webp / bmp 格式的图片");
            }
            fileReferenceMarker.ifAvailable(marker -> marker.markReferenced(href));
            log.info("轮播图图片登记成功: carouselId={}, href={}", carouselId, href);
            return R.ok(href);
        } catch (ServiceException e) {
            log.warn("[轮播图登记] 被拒绝: {}", e.getMessage());
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("[轮播图登记] 失败", e);
            return R.fail("登记失败，请稍后重试或联系管理员");
        }
    }

    @SuppressWarnings("unchecked")
    private static List<CarouselListVO> items(Map<String, Object> result) {
        Object value = result == null ? null : result.get("items");
        return value instanceof List<?> list ? (List<CarouselListVO>) list : List.of();
    }

    // 图片文件统一由 /admin/file_upload/direct 管理；本控制器只保存统一附件服务返回的 fileHref。
}
