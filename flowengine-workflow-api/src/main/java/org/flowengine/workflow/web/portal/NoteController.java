package org.flowengine.workflow.web.portal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.portal.dto.NoteDTO;
import org.flowengine.workflow.application.portal.dto.NoteLabelDTO;
import org.flowengine.workflow.application.portal.dto.NoteShareDTO;
import org.flowengine.workflow.application.portal.dto.NoteRecordDTO;
import org.flowengine.workflow.application.portal.dto.NoteAppendixDTO;
import org.flowengine.workflow.application.portal.dto.NoteAppendixAddDTO;
import org.flowengine.workflow.application.portal.service.NoteApplicationService;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import org.springframework.validation.annotation.Validated;

/**
 * 笔记控制器
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/portal/note")
@Tag(name = "笔记管理", description = "笔记的增删改查、分享和操作记录管理")
public class NoteController {

    private final NoteApplicationService noteService;

    // -------------------- 笔记 CRUD --------------------

    /**
     * 获取笔记列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取笔记列表", description = "分页获取用户的笔记列表")
    public R<List<NoteDTO>> getNotes(
            @Parameter(description = "当前用户ID") @RequestParam String userId,
            @Parameter(description = "页码") @RequestParam(required = false, defaultValue = "1") int page,
            @Parameter(description = "每页数量") @RequestParam(required = false, defaultValue = "20") int pageSize) {
        List<NoteDTO> notes = noteService.getNotes(userId, page, pageSize);
        return R.ok(notes);
    }

    /**
     * 获取置顶笔记
     */
    @GetMapping("/top")
    @Operation(summary = "获取置顶笔记", description = "获取当前用户的置顶笔记列表")
    public R<List<NoteDTO>> getTopNotes(
            @Parameter(description = "当前用户ID") @RequestParam String userId) {
        return R.ok(noteService.getTopNotes(userId));
    }

    /**
     * 获取星标笔记
     */
    @GetMapping("/star")
    @Operation(summary = "获取星标笔记", description = "获取当前用户的星标笔记列表")
    public R<List<NoteDTO>> getStarNotes(
            @Parameter(description = "当前用户ID") @RequestParam String userId) {
        return R.ok(noteService.getStarNotes(userId));
    }

    /**
     * 获取笔记详情
     */
    @GetMapping("/{id}")
    @Operation(summary = "获取笔记详情", description = "根据ID获取笔记详细信息，自动增加阅读数")
    public R<NoteDTO> getNoteById(
            @Parameter(description = "笔记ID") @PathVariable Long id,
            @Parameter(description = "当前用户ID") @RequestParam String userId) {
        NoteDTO note = noteService.getNoteById(id, userId);
        return R.ok(note);
    }

    /**
     * 搜索笔记
     */
    @GetMapping("/search")
    @Operation(summary = "搜索笔记", description = "按关键词搜索笔记（标题和内容）")
    public R<List<NoteDTO>> searchNotes(
            @Parameter(description = "当前用户ID") @RequestParam String userId,
            @Parameter(description = "搜索关键词") @RequestParam String keyword) {
        return R.ok(noteService.searchNotes(userId, keyword));
    }

    /**
     * 创建笔记
     */
    @PostMapping
    @Operation(summary = "创建笔记", description = "创建一个新的笔记")
    public R<Long> createNote(
            @Parameter(description = "笔记信息") @RequestBody NoteDTO dto) {
        String operator = "admin";
        Long id = noteService.createNote(dto, operator);
        return R.ok(id);
    }

    /**
     * 更新笔记
     */
    @PutMapping("/{id}")
    @Operation(summary = "更新笔记", description = "更新指定笔记的内容")
    public R<Void> updateNote(
            @Parameter(description = "笔记ID") @PathVariable Long id,
            @Parameter(description = "笔记信息") @RequestBody NoteDTO dto) {
        String operator = "admin";
        noteService.updateNote(id, dto, operator);
        return R.ok();
    }

    /**
     * 删除笔记（逻辑删除）
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除笔记", description = "删除指定笔记（逻辑删除）")
    public R<Void> deleteNote(
            @Parameter(description = "笔记ID") @PathVariable Long id,
            @Parameter(description = "当前用户ID") @RequestParam String userId) {
        String operator = "admin";
        noteService.deleteNote(id, userId, operator);
        return R.ok();
    }

    /**
     * 永久删除笔记
     */
    @DeleteMapping("/{id}/permanent")
    @Operation(summary = "永久删除", description = "永久删除笔记（不可恢复）")
    public R<Void> permanentDeleteNote(
            @Parameter(description = "笔记ID") @PathVariable Long id,
            @Parameter(description = "当前用户ID") @RequestParam String userId) {
        noteService.permanentDeleteNote(id, userId);
        return R.ok();
    }

    /**
     * 恢复已删除笔记
     */
    @PostMapping("/{id}/restore")
    @Operation(summary = "恢复笔记", description = "恢复已删除的笔记")
    public R<Void> restoreNote(
            @Parameter(description = "笔记ID") @PathVariable Long id,
            @Parameter(description = "当前用户ID") @RequestParam String userId) {
        String operator = "admin";
        noteService.restoreNote(id, userId, operator);
        return R.ok();
    }

    /**
     * 切换置顶状态
     */
    @PutMapping("/{id}/top")
    @Operation(summary = "切换置顶", description = "切换笔记的置顶状态")
    public R<Void> toggleTop(
            @Parameter(description = "笔记ID") @PathVariable Long id,
            @Parameter(description = "当前用户ID") @RequestParam String userId) {
        String operator = "admin";
        noteService.toggleTop(id, userId, operator);
        return R.ok();
    }

    /**
     * 切换星标状态
     */
    @PutMapping("/{id}/star")
    @Operation(summary = "切换星标", description = "切换笔记的星标状态")
    public R<Void> toggleStar(
            @Parameter(description = "笔记ID") @PathVariable Long id,
            @Parameter(description = "当前用户ID") @RequestParam String userId) {
        String operator = "admin";
        noteService.toggleStar(id, userId, operator);
        return R.ok();
    }

    // -------------------- 标签管理 --------------------

    /**
     * 获取标签列表
     */
    @GetMapping("/label/list")
    @Operation(summary = "获取标签列表", description = "获取当前用户的所有笔记标签")
    public R<List<NoteLabelDTO>> getLabels(
            @Parameter(description = "当前用户ID") @RequestParam String userId) {
        return R.ok(noteService.getLabels(userId));
    }

    /**
     * 创建标签
     */
    @PostMapping("/label")
    @Operation(summary = "创建标签", description = "创建一个新的笔记标签")
    public R<Long> createLabel(
            @Parameter(description = "当前用户ID") @RequestParam String userId,
            @Parameter(description = "标签信息") @RequestBody NoteLabelDTO dto) {
        Long id = noteService.createLabel(dto, userId);
        return R.ok(id);
    }

    /**
     * 删除标签
     */
    @DeleteMapping("/label/{id}")
    @Operation(summary = "删除标签", description = "删除指定的笔记标签")
    public R<Void> deleteLabel(
            @Parameter(description = "标签ID") @PathVariable Long id,
            @Parameter(description = "当前用户ID") @RequestParam String userId) {
        noteService.deleteLabel(id, userId);
        return R.ok();
    }

    // -------------------- 分享管理 --------------------

    /**
     * 获取笔记分享列表
     */
    @GetMapping("/{id}/share/list")
    @Operation(summary = "获取分享列表", description = "获取指定笔记的所有分享记录")
    public R<List<NoteShareDTO>> getShares(
            @Parameter(description = "笔记ID") @PathVariable Long id) {
        return R.ok(noteService.getShares(id));
    }

    /**
     * 创建分享
     */
    @PostMapping("/{id}/share")
    @Operation(summary = "创建分享", description = "为指定笔记创建分享链接")
    public R<String> createShare(
            @Parameter(description = "笔记ID") @PathVariable Long id,
            @Parameter(description = "分享信息") @RequestBody NoteShareDTO dto) {
        String operator = "admin";
        String shareCode = noteService.createShare(id, dto, operator);
        return new R<>(R.SUCCESS_CODE, "success", shareCode);
    }

    /**
     * 根据分享码获取分享
     */
    @GetMapping("/share/{shareCode}")
    @Operation(summary = "获取分享内容", description = "根据分享码获取分享的笔记信息")
    public R<NoteShareDTO> getShareByCode(
            @Parameter(description = "分享码") @PathVariable String shareCode) {
        NoteShareDTO share = noteService.getShareByCode(shareCode);
        return R.ok(share);
    }

    /**
     * 禁用分享
     */
    @PutMapping("/share/{id}/disable")
    @Operation(summary = "禁用分享", description = "禁用指定的分享链接")
    public R<Void> disableShare(
            @Parameter(description = "分享ID") @PathVariable Long id) {
        noteService.disableShare(id);
        return R.ok();
    }

    // -------------------- 操作记录 --------------------

    /**
     * 获取笔记操作记录
     */
    @GetMapping("/{id}/records")
    @Operation(summary = "获取操作记录", description = "获取指定笔记的操作日志")
    public R<List<NoteRecordDTO>> getNoteRecords(
            @Parameter(description = "笔记ID") @PathVariable Long id,
            @Parameter(description = "返回数量限制") @RequestParam(required = false, defaultValue = "50") int limit) {
        return R.ok(noteService.getNoteRecords(id, limit));
    }

    // -------------------- 附件管理 --------------------

    /**
     * 获取笔记附件列表
     */
    @GetMapping("/{noteId}/appendix/list")
    @Operation(summary = "获取附件列表", description = "获取指定笔记的所有附件")
    public R<List<NoteAppendixDTO>> getAppendixList(
            @Parameter(description = "笔记ID") @PathVariable Long noteId) {
        return R.ok(noteService.getAppendixList(noteId));
    }

    /**
     * 获取单个附件详情
     */
    @GetMapping("/{noteId}/appendix/{id}")
    @Operation(summary = "获取附件详情", description = "获取指定附件的详细信息")
    public R<NoteAppendixDTO> getAppendixById(
            @Parameter(description = "笔记ID") @PathVariable Long noteId,
            @Parameter(description = "附件ID") @PathVariable Long id) {
        NoteAppendixDTO appendix = noteService.getAppendixById(noteId, id);
        return R.ok(appendix);
    }

    /**
     * 添加附件到笔记
     */
    @PostMapping("/{noteId}/appendix")
    @Operation(summary = "添加附件", description = "将文件关联到指定笔记")
    public R<Long> addAppendix(
            @Parameter(description = "笔记ID") @PathVariable Long noteId,
            @Parameter(description = "附件信息") @Validated @RequestBody NoteAppendixAddDTO dto) {
        String operator = "admin";
        Long id = noteService.addAppendix(noteId, dto, operator);
        return R.ok(id);
    }

    /**
     * 删除笔记附件
     */
    @DeleteMapping("/{noteId}/appendix/{id}")
    @Operation(summary = "删除附件", description = "删除指定笔记的附件关联")
    public R<Void> deleteAppendix(
            @Parameter(description = "笔记ID") @PathVariable Long noteId,
            @Parameter(description = "附件ID") @PathVariable Long id) {
        String operator = "admin";
        noteService.deleteAppendix(noteId, id, operator);
        return R.ok();
    }

    /**
     * 批量删除笔记附件
     */
    @DeleteMapping("/{noteId}/appendix")
    @Operation(summary = "批量删除附件", description = "批量删除笔记的多个附件")
    public R<Void> deleteAppendixBatch(
            @Parameter(description = "笔记ID") @PathVariable Long noteId,
            @Parameter(description = "附件ID列表") @RequestParam List<Long> ids) {
        String operator = "admin";
        noteService.deleteAppendixBatch(noteId, ids, operator);
        return R.ok();
    }

    /**
     * 更新附件排序
     */
    @PutMapping("/{noteId}/appendix/{id}/sort")
    @Operation(summary = "更新附件排序", description = "更新附件在笔记中的排序位置")
    public R<Void> updateAppendixSort(
            @Parameter(description = "笔记ID") @PathVariable Long noteId,
            @Parameter(description = "附件ID") @PathVariable Long id,
            @Parameter(description = "排序号") @RequestParam Integer sortOrder) {
        String operator = "admin";
        noteService.updateAppendixSortOrder(noteId, id, sortOrder, operator);
        return R.ok();
    }
}
