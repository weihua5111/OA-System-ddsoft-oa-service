package org.flowengine.admin.web.library.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.library.service.IEbookService;
import org.flowengine.admin.web.library.dto.*;
import org.flowengine.admin.web.library.vo.EbookChapterVO;
import org.flowengine.admin.web.library.vo.EbookVO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 电子书管理控制器
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feEbookController")
@RequiredArgsConstructor
@RequestMapping("/fe/library/ebook")
@Tag(name = "电子书管理", description = "电子书管理相关接口")
public class EbookController {

    private final IEbookService ebookService;

    @Operation(summary = "电子书分页列表")
    @SaCheckPermission("ebook:list")
    @PostMapping("/list")
    public R<Page<EbookVO>> list(@RequestBody EbookQueryDTO query) {
        return R.ok(ebookService.queryPage(query));
    }

    @Operation(summary = "电子书详情")
    @SaCheckPermission("ebook:query")
    @GetMapping("/{id}")
    public R<EbookVO> getById(@PathVariable Long id) {
        return R.ok(ebookService.getById(id));
    }

    @Operation(summary = "创建电子书")
    @SaCheckPermission("ebook:add")
    @PostMapping
    public R<Long> create(@Validated @RequestBody EbookCreateDTO dto) {
        if (!ebookService.checkCodeUnique(dto.getEbookName(), null)) {
            return R.fail("电子书名称已存在");
        }
        Long id = ebookService.create(dto);
        return R.ok(id);
    }

    @Operation(summary = "更新电子书")
    @SaCheckPermission("ebook:edit")
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable Long id, @Validated @RequestBody EbookUpdateDTO dto) {
        dto.setId(id);
        ebookService.update(dto);
        return R.ok();
    }

    @Operation(summary = "删除电子书")
    @SaCheckPermission("ebook:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        ebookService.delete(id);
        return R.ok();
    }

    @Operation(summary = "发布电子书")
    @SaCheckPermission("ebook:edit")
    @PostMapping("/{id}/publish")
    public R<Void> publish(@PathVariable Long id) {
        ebookService.publish(id);
        return R.ok();
    }

    @Operation(summary = "下架电子书")
    @SaCheckPermission("ebook:edit")
    @PostMapping("/{id}/unpublish")
    public R<Void> unpublish(@PathVariable Long id) {
        ebookService.unpublish(id);
        return R.ok();
    }

    @Operation(summary = "阅读电子书")
    @SaCheckPermission("ebook:query")
    @GetMapping("/read/{id}")
    public R<EbookVO> read(@PathVariable Long id) {
        return R.ok(ebookService.read(id));
    }

    @Operation(summary = "添加章节")
    @SaCheckPermission("ebook:add")
    @PostMapping("/{id}/chapter")
    public R<Long> addChapter(@PathVariable Long id, @Validated @RequestBody ChapterCreateDTO dto) {
        dto.setEbookId(id);
        Long chapterId = ebookService.addChapter(id, dto);
        return R.ok(chapterId);
    }

    @Operation(summary = "更新章节")
    @SaCheckPermission("ebook:edit")
    @PutMapping("/chapter/{id}")
    public R<Void> updateChapter(@PathVariable Long id, @Validated @RequestBody ChapterUpdateDTO dto) {
        dto.setId(id);
        ebookService.updateChapter(dto);
        return R.ok();
    }

    @Operation(summary = "删除章节")
    @SaCheckPermission("ebook:remove")
    @DeleteMapping("/chapter/{id}")
    public R<Void> deleteChapter(@PathVariable Long id) {
        ebookService.deleteChapter(id);
        return R.ok();
    }

    @Operation(summary = "获取章节列表")
    @SaCheckPermission("ebook:query")
    @GetMapping("/chapter/{ebookId}")
    public R<List<EbookChapterVO>> getChapters(@PathVariable Long ebookId) {
        return R.ok(ebookService.getChapters(ebookId));
    }

    @Operation(summary = "章节详情")
    @SaCheckPermission("ebook:query")
    @GetMapping("/chapter/detail/{id}")
    public R<EbookChapterVO> getChapterById(@PathVariable Long id) {
        return R.ok(ebookService.getChapterById(id));
    }

    @Operation(summary = "电子书评分")
    @SaCheckPermission("ebook:edit")
    @PostMapping("/{id}/score")
    public R<Void> score(@PathVariable Long id, @Validated @RequestBody ScoreDTO dto) {
        ebookService.score(id, dto);
        return R.ok();
    }
}
