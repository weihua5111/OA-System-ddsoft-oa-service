package org.flowengine.market.admin.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import org.flowengine.common.mybatis.core.page.PageQuery;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.common.web.core.BaseController;
import org.flowengine.market.admin.domain.bo.MarketCourseBo;
import org.flowengine.market.admin.domain.bo.MarketCourseChapterBo;
import org.flowengine.market.admin.domain.entity.MarketCourse;
import org.flowengine.market.admin.domain.entity.MarketCourseChapter;
import org.flowengine.market.admin.service.IMarketCourseService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 课程 Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Validated
@Tag(name = "课程管理", description = "课程管理")
@RestController
@RequestMapping("/market/course")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class MarketCourseController extends BaseController {

    private final IMarketCourseService service;

    /**
     * 分页查询课程列表
     */
    @SaCheckPermission("market:course:list")
    @Operation(summary = "获取课程列表")
    @GetMapping("/list")
    public R<TableDataInfo<MarketCourse>> list(MarketCourseBo bo, PageQuery pageQuery) {
        IPage<MarketCourse> page = service.queryPageList(bo);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 获取课程详情
     */
    @SaCheckPermission("market:course:list")
    @Operation(summary = "获取课程详情")
    @GetMapping("/{id}")
    public R<MarketCourse> detail(@PathVariable String id) {
        return R.ok(service.getById(id));
    }

    /**
     * 创建课程
     */
    @SaCheckPermission("market:course:add")
    @Operation(summary = "创建课程")
    @Log(title = "课程管理", businessType = BusinessType.INSERT)
    @PostMapping
    public R<Void> add(@Validated @RequestBody MarketCourseBo bo) {
        return toAjax(service.insert(bo));
    }

    /**
     * 修改课程
     */
    @SaCheckPermission("market:course:edit")
    @Operation(summary = "修改课程")
    @Log(title = "课程管理", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public R<Void> edit(@PathVariable String id, @Validated @RequestBody MarketCourseBo bo) {
        bo.setId(id);
        return toAjax(service.update(bo));
    }

    /**
     * 删除课程
     */
    @SaCheckPermission("market:course:remove")
    @Operation(summary = "删除课程")
    @Log(title = "课程管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable String id) {
        return toAjax(service.deleteById(id));
    }

    /**
     * 获取章节列表
     */
    @SaCheckPermission("market:course:list")
    @Operation(summary = "获取章节列表")
    @GetMapping("/{id}/chapter/list")
    public R<TableDataInfo<MarketCourseChapter>> chapterList(@PathVariable String id) {
        IPage<MarketCourseChapter> page = service.queryChapterPageList(id);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 添加章节
     */
    @SaCheckPermission("market:course:add")
    @Operation(summary = "添加章节")
    @Log(title = "课程管理", businessType = BusinessType.INSERT)
    @PostMapping("/{id}/chapter")
    public R<Void> addChapter(@PathVariable String id, @Validated @RequestBody MarketCourseChapterBo bo) {
        bo.setCourseId(id);
        return toAjax(service.insertChapter(bo));
    }

    /**
     * 修改章节
     */
    @SaCheckPermission("market:course:edit")
    @Operation(summary = "修改章节")
    @Log(title = "课程管理", businessType = BusinessType.UPDATE)
    @PutMapping("/chapter/{chapterId}")
    public R<Void> editChapter(
            @PathVariable String chapterId,
            @Validated @RequestBody MarketCourseChapterBo bo) {
        bo.setId(chapterId);
        return toAjax(service.updateChapter(bo));
    }

    /**
     * 删除章节
     */
    @SaCheckPermission("market:course:remove")
    @Operation(summary = "删除章节")
    @Log(title = "课程管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/chapter/{chapterId}")
    public R<Void> removeChapter(@PathVariable String chapterId) {
        return toAjax(service.deleteChapterById(chapterId));
    }

    /**
     * 开始学习
     */
    @Operation(summary = "开始学习")
    @Log(title = "课程管理", businessType = BusinessType.UPDATE)
    @GetMapping("/{id}/study")
    public R<Void> study(@PathVariable String id) {
        return toAjax(service.study(id));
    }

    /**
     * 收藏课程
     */
    @Operation(summary = "收藏课程")
    @Log(title = "课程管理", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/favorite")
    public R<Void> favorite(@PathVariable String id) {
        return toAjax(service.favorite(id));
    }
}
