package org.flowengine.admin.web.library.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.library.service.ILibraryDocumentService;
import org.flowengine.admin.application.library.service.ILibraryService;
import org.flowengine.admin.web.library.dto.*;
import org.flowengine.admin.web.library.vo.DocumentTreeVO;
import org.flowengine.admin.web.library.vo.LibraryDocumentVO;
import org.flowengine.admin.web.library.vo.LibraryTreeVO;
import org.flowengine.admin.web.library.vo.LibraryVO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 知识库管理控制器
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feLibraryController")
@RequiredArgsConstructor
@RequestMapping("/fe/library")
@Tag(name = "知识库管理", description = "知识库管理相关接口")
public class LibraryController {

    private final ILibraryService libraryService;
    private final ILibraryDocumentService documentService;

    // ==================== 知识库管理接口 ====================

    @Operation(summary = "知识库分页列表")
    @SaCheckPermission("library:list")
    @PostMapping("/list")
    public R<Page<LibraryVO>> list(@RequestBody LibraryQueryDTO query) {
        return R.ok(libraryService.queryPage(query));
    }

    @Operation(summary = "知识库详情")
    @SaCheckPermission("library:query")
    @GetMapping("/{id}")
    public R<LibraryVO> getById(@PathVariable Long id) {
        return R.ok(libraryService.getById(id));
    }

    @Operation(summary = "创建知识库")
    @SaCheckPermission("library:add")
    @PostMapping
    public R<Long> create(@Validated @RequestBody LibraryCreateDTO dto) {
        if (!libraryService.checkCodeUnique(dto.getLibraryName(), null)) {
            return R.fail("知识库名称已存在");
        }
        Long id = libraryService.create(dto);
        return R.ok(id);
    }

    @Operation(summary = "更新知识库")
    @SaCheckPermission("library:edit")
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable Long id, @Validated @RequestBody LibraryUpdateDTO dto) {
        dto.setId(id);
        libraryService.update(dto);
        return R.ok();
    }

    @Operation(summary = "删除知识库")
    @SaCheckPermission("library:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        libraryService.delete(id);
        return R.ok();
    }

    @Operation(summary = "知识库树形结构")
    @SaCheckPermission("library:list")
    @GetMapping("/tree")
    public R<List<LibraryTreeVO>> getTree() {
        return R.ok(libraryService.getTree());
    }

    @Operation(summary = "发布知识库")
    @SaCheckPermission("library:edit")
    @PostMapping("/{id}/publish")
    public R<Void> publish(@PathVariable Long id) {
        libraryService.publish(id);
        return R.ok();
    }

    @Operation(summary = "下架知识库")
    @SaCheckPermission("library:edit")
    @PostMapping("/{id}/unpublish")
    public R<Void> unpublish(@PathVariable Long id) {
        libraryService.unpublish(id);
        return R.ok();
    }

    // ==================== 文档管理接口 ====================

    @Operation(summary = "文档分页列表")
    @SaCheckPermission("library:list")
    @PostMapping("/document/list")
    public R<Page<LibraryDocumentVO>> listDocument(@RequestBody LibraryDocumentQueryDTO query) {
        return R.ok(documentService.queryPage(query));
    }

    @Operation(summary = "创建文档")
    @SaCheckPermission("library:add")
    @PostMapping("/document")
    public R<Long> createDocument(@Validated @RequestBody LibraryDocumentCreateDTO dto) {
        Long id = documentService.create(dto);
        return R.ok(id);
    }

    @Operation(summary = "更新文档")
    @SaCheckPermission("library:edit")
    @PutMapping("/document/{id}")
    public R<Void> updateDocument(@PathVariable Long id, @Validated @RequestBody LibraryDocumentUpdateDTO dto) {
        dto.setId(id);
        documentService.update(dto);
        return R.ok();
    }

    @Operation(summary = "删除文档")
    @SaCheckPermission("library:remove")
    @DeleteMapping("/document/{id}")
    public R<Void> deleteDocument(@PathVariable Long id) {
        documentService.delete(id);
        return R.ok();
    }

    @Operation(summary = "预览文档")
    @SaCheckPermission("library:query")
    @GetMapping("/document/preview/{id}")
    public R<LibraryDocumentVO> previewDocument(@PathVariable Long id) {
        return R.ok(documentService.preview(id));
    }

    @Operation(summary = "文档树形结构")
    @SaCheckPermission("library:list")
    @GetMapping("/document/tree/{libraryId}")
    public R<List<DocumentTreeVO>> getDocumentTree(@PathVariable Long libraryId) {
        return R.ok(documentService.getTree(libraryId));
    }

    @Operation(summary = "获取置顶文档")
    @SaCheckPermission("library:query")
    @GetMapping("/document/top/{libraryId}")
    public R<List<LibraryDocumentVO>> getTopDocuments(@PathVariable Long libraryId) {
        return R.ok(documentService.getTopDocuments(libraryId));
    }

    @Operation(summary = "获取推荐文档")
    @SaCheckPermission("library:query")
    @GetMapping("/document/recommend/{libraryId}")
    public R<List<LibraryDocumentVO>> getRecommendDocuments(@PathVariable Long libraryId) {
        return R.ok(documentService.getRecommendDocuments(libraryId));
    }
}
