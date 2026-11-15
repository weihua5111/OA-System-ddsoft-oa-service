package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.security.FileSecurityValidator;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.flowengine.admin.application.business.service.CarouselService;
import org.flowengine.admin.domain.model.business.entity.CarouselEntity;
import org.flowengine.admin.infrastructure.business.mapper.CarouselMapper;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 个人设置 - 轮播图管理控制器
 * 路径：/system/carousel/*
 * 参照oa-jees… CarouselApiController实现
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feCarouselAdminController")
@RequiredArgsConstructor
@Tag(name = "个人设置-轮播图管理", description = "轮播图管理相关接口")
@RequestMapping("/system/carousel")
public class CarouselAdminController {

    private final CarouselService carouselService;
    private final CarouselMapper carouselMapper;

    /** 轮播图目录由静态映射对外可读，后缀必须收口到图片类型，避免脚本文件同域执行。 */
    private static final Set<String> ALLOWED_IMAGE_SUFFIXES =
        Set.of("png", "jpg", "jpeg", "gif", "webp", "bmp");

    // ==================== 查询接口 ====================

    /**
     * 获取轮播图列表
     * 20261002-整改：前端 fetchGetCarouselList 期望 res.data 为数组（basics.vue、carousel-setting.vue 直接赋数组），
     * 由原分页 Map 改为直接返回 records 数组
     */
    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "获取轮播图列表")
    public R<List<CarouselEntity>> list(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer pageNo,
            @Parameter(description = "每页条数") @RequestParam(defaultValue = "10") Integer pageSize) {
        log.info("获取轮播图列表: pageNo={}, pageSize={}", pageNo, pageSize);
        Page<CarouselEntity> page = new Page<>(pageNo, pageSize);
        LambdaQueryWrapper<CarouselEntity> wrapper = new LambdaQueryWrapper<>();
        // del_flag 在 PostgreSQL 中是字符类型，使用字符串比较
        // 2026-08-08 修复：原 getSort 已重命名为 getSortOrder，对应 PostgreSQL sys_carousel.sort_order 列。
        wrapper.eq(CarouselEntity::getDelFlag, "0")
               .orderByAsc(CarouselEntity::getSortOrder);
        Page<CarouselEntity> pageResult = carouselMapper.selectPage(page, wrapper);
        return R.ok(pageResult.getRecords());
    }

    /**
     * 获取轮播图详情（含图片列表）
     * 参照旧：CarouselApiController - GET /admin/carousel/detail/{id}
     */
    @SaCheckLogin
    @GetMapping("/detail")
    @Operation(summary = "获取轮播图详情")
    public R<CarouselEntity> detail(@Parameter(description = "轮播图ID") @RequestParam Long id) {
        log.info("获取轮播图详情: id={}", id);
        CarouselEntity entity = carouselService.getById(id);
        if (entity == null) {
            return R.fail("轮播图不存在");
        }
        return R.ok(entity);
    }

    // ==================== 保存接口 ====================

    /**
     * 新增轮播图
     * 参照旧：CarouselApiController - POST /admin/carousel/add
     */
    @SaCheckPermission("system:carousel:add")
    @PostMapping("/add")
    @Operation(summary = "新增轮播图")
    public R<Long> add(@Validated @RequestBody CarouselEntity entity) {
        log.info("新增轮播图: name={}", entity.getName());
        entity.setId(null);
        carouselService.saveCarousel(entity);
        return R.ok(entity.getId());
    }

    /**
     * 更新轮播图
     * 参照旧：CarouselApiController - PUT /admin/carousel/update
     */
    @SaCheckPermission("system:carousel:edit")
    @PostMapping("/update")
    @Operation(summary = "更新轮播图")
    public R<Void> update(@Validated @RequestBody CarouselEntity entity) {
        log.info("更新轮播图: id={}", entity.getId());
        if (entity.getId() == null) {
            return R.fail("轮播图ID不能为空");
        }
        carouselService.saveCarousel(entity);
        return R.ok();
    }

    // ==================== 删除接口 ====================

    /**
     * 删除轮播图
     * 参照旧：CarouselApiController - DELETE /admin/carousel/delete/{id}
     */
    @SaCheckPermission("system:carousel:remove")
    @DeleteMapping("/delete")
    @Operation(summary = "删除轮播图")
    public R<Void> delete(@Parameter(description = "轮播图ID") @RequestParam Long id) {
        log.info("删除轮播图: id={}", id);
        return toAjax(carouselService.deleteCarousel(id));
    }

    // ==================== 图片相关接口 ====================

    /**
     * 添加轮播图片
     * 参照旧：CarouselApiController - POST /admin/carousel/image/add
     */
    @SaCheckPermission("system:carousel:edit")
    @PostMapping("/image/add")
    @Operation(summary = "添加轮播图片")
    public R<Void> addImage(@RequestBody Map<String, Object> data) {
        log.info("添加轮播图片: carouselId={}", data.get("carouselId"));
        // TODO: 实现添加轮播图片逻辑
        // oa-jees…系统字段：carouselId, name, imgUrl, title, titleFontSize, titleColor, titlePosition, subtitle, sortOrder
        return R.ok();
    }

    /**
     * 更新轮播图片
     * 参照旧：CarouselApiController - PUT /admin/carousel/image/update
     */
    @SaCheckPermission("system:carousel:edit")
    @PostMapping("/image/update")
    @Operation(summary = "更新轮播图片")
    public R<Void> updateImage(@RequestBody Map<String, Object> data) {
        log.info("更新轮播图片: id={}", data.get("id"));
        // TODO: 实现更新轮播图片逻辑
        return R.ok();
    }

    /**
     * 删除轮播图片
     * 参照旧：CarouselApiController - DELETE /admin/carousel/image/delete/{id}
     */
    @SaCheckPermission("system:carousel:remove")
    @DeleteMapping("/image/delete")
    @Operation(summary = "删除轮播图片")
    public R<Void> deleteImage(@Parameter(description = "图片ID") @RequestParam Long id) {
        log.info("删除轮播图片: id={}", id);
        // TODO: 实现删除轮播图片逻辑
        return R.ok();
    }

    /**
     * 上传轮播图片
     * 参照旧：CarouselApiController - POST /admin/carousel/image/upload
     */
    @SaCheckPermission("system:carousel:edit")
    @PostMapping("/image/upload")
    @Operation(summary = "上传轮播图片")
    public R<String> uploadImage(
            @Parameter(description = "轮播图ID") @RequestParam Long carouselId,
            @Parameter(description = "图片文件") @RequestParam("file") MultipartFile file) {
        try {
            log.info("上传轮播图片: carouselId={}, fileName={}", carouselId, file.getOriginalFilename());

            // 与统一上传入口使用同一套内容校验（魔数 + 可执行文件黑名单）：
            // 该目录由 /carousel/*/*.* 静态映射匿名可读，仅凭后缀判断会被伪装内容绕过。
            FileSecurityValidator.ValidationResult validation = FileSecurityValidator.validate(file);
            if (!validation.isValid()) {
                log.warn("[轮播图上传] 安全校验未通过: {}, filename={}",
                    validation.getMessage(), validation.getOriginalName());
                return R.fail(validation.getMessage());
            }

            String originalFilename = file.getOriginalFilename();
            String suffix = originalFilename != null && originalFilename.contains(".")
                ? originalFilename.substring(originalFilename.lastIndexOf(".") + 1).toLowerCase(Locale.ROOT)
                : "";
            // html/svg/xml 会被同源当脚本执行，任意后缀还可能被容器解析；
            // 后缀同时决定物理文件名，故必须在落盘前收口到图片白名单。
            if (!ALLOWED_IMAGE_SUFFIXES.contains(suffix)) {
                log.warn("[轮播图上传] 非图片后缀被拒绝: suffix={}", suffix);
                return R.fail("仅支持 png / jpg / jpeg / gif / webp / bmp 格式的图片");
            }

            String saveDir = FileStorageUtils.ensureDirectory(FileStorageUtils.MODULE_CAROUSEL);
            String savedName = UUID.randomUUID() + "." + suffix;
            // 用 Paths 拼接而非字符串相加，避免后缀携带路径分隔符造成目录穿越。
            java.io.File destFile = Paths.get(saveDir, savedName).toFile();
            file.transferTo(destFile);

            // 生成访问URL
            String imageUrl = FileStorageUtils.buildRelativePath(FileStorageUtils.MODULE_CAROUSEL, savedName);
            return R.ok(imageUrl);
        } catch (IOException e) {
            log.error("上传轮播图片失败", e);
            // IO 异常消息可能带本机绝对路径，不回显给调用方。
            return R.fail("上传失败，请稍后重试或联系管理员");
        }
    }

    // ==================== 辅助方法 ====================

    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }
}
