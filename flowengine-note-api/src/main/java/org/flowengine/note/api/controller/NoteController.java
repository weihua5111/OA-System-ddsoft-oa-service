package org.flowengine.note.api.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.note.application.dto.*;
import org.flowengine.note.application.service.NoteApplicationService;
import org.flowengine.common.result.Result;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * Controller for note operations
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/note")
@Tag(name = "Note API", description = "Note management API")
@SaCheckLogin
public class NoteController {

    private final NoteApplicationService applicationService;

    @PostMapping("/operation")
    @Operation(summary = "Note operation", description = "Create or update note")
    public Result<NoteDTO> operation(
            @RequestBody @Validated NoteSaveDTO dto,
            HttpServletRequest request) {
        Long userId = SecurityUtils.getUserId();
        if (dto.id() != null) {
            return Result.success(applicationService.updateNote(dto, userId));
        }
        return Result.success(applicationService.createNote(dto, userId));
    }

    @PostMapping("/list")
    @Operation(summary = "Get note list", description = "Get user's notes")
    public Result<List<NoteDTO>> getList() {
        Long userId = SecurityUtils.getUserId();
        return Result.success(applicationService.getUserNotes(userId));
    }

    @GetMapping("/search")
    @Operation(summary = "Search notes", description = "Search user notes by keyword")
    public Result<List<NoteDTO>> search(@RequestParam String keyword) {
        Long userId = SecurityUtils.getUserId();
        return Result.success(applicationService.searchNotes(userId, keyword));
    }

    @GetMapping("/recycle-bin")
    @Operation(summary = "Get recycle bin", description = "Get logically deleted notes")
    public Result<List<NoteDTO>> recycleBin() {
        Long userId = SecurityUtils.getUserId();
        return Result.success(applicationService.getDeletedNotes(userId));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get note", description = "Get note by ID")
    public Result<NoteDTO> getNote(
            @Parameter(description = "Note ID") @PathVariable Long id) {
        Long userId = SecurityUtils.getUserId();
        return Result.success(applicationService.getNote(id, userId));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete note", description = "Delete note by ID")
    public Result<Void> delete(
            @Parameter(description = "Note ID") @PathVariable Long id) {
        Long userId = SecurityUtils.getUserId();
        applicationService.deleteNote(id, userId);
        return Result.success();
    }

    @PutMapping("/{id}/top")
    @Operation(summary = "Toggle pinned", description = "Toggle pinned flag of a note")
    public Result<Void> toggleTop(@PathVariable Long id) {
        applicationService.toggleTop(id, SecurityUtils.getUserId());
        return Result.success();
    }

    @PutMapping("/{id}/star")
    @Operation(summary = "Toggle starred", description = "Toggle starred flag of a note")
    public Result<Void> toggleStar(@PathVariable Long id) {
        applicationService.toggleStar(id, SecurityUtils.getUserId());
        return Result.success();
    }

    @PostMapping("/{id}/restore")
    @Operation(summary = "Restore note", description = "Restore a logically deleted note")
    public Result<Void> restore(@PathVariable Long id) {
        applicationService.restoreNote(id, SecurityUtils.getUserId());
        return Result.success();
    }

    @DeleteMapping("/{id}/permanent")
    @Operation(summary = "Permanently delete note", description = "Delete a note permanently")
    public Result<Void> permanentDelete(@PathVariable Long id) {
        applicationService.permanentDeleteNote(id, SecurityUtils.getUserId());
        return Result.success();
    }

    // ==================== Label operations ====================

    @PostMapping("/label/operation")
    @Operation(summary = "Label operation", description = "Create or delete label")
    public Result<Void> labelOperation(
            @RequestBody @Validated NoteLabelSaveDTO dto) {
        Long userId = SecurityUtils.getUserId();
        if (dto.id() != null) {
            applicationService.deleteLabel(dto.id(), userId);
        } else {
            applicationService.createLabel(dto, userId);
        }
        return Result.success();
    }

    @GetMapping("/label/list")
    @Operation(summary = "Get label list", description = "Get user's labels")
    public Result<List<NoteLabelDTO>> getLabelList() {
        Long userId = SecurityUtils.getUserId();
        return Result.success(applicationService.getUserLabels(userId));
    }

    // ==================== Share operations ====================

    @PostMapping("/{id}/share")
    @Operation(summary = "Share note", description = "Share a note to others")
    public Result<NoteShareResponseDTO> share(
            @Parameter(description = "Note ID") @PathVariable Long id,
            @RequestBody NoteShareDTO dto) {
        Long userId = SecurityUtils.getUserId();
        return Result.success(applicationService.shareNote(dto, userId));
    }

    @GetMapping("/shared/{token}")
    @Operation(summary = "Access shared note", description = "Access note by share token")
    public Result<NoteShareResponseDTO> shared(
            @Parameter(description = "Share token") @PathVariable String token) {
        return Result.success(applicationService.getShareByToken(token));
    }

    // ==================== Auth operations ====================

    @PostMapping("/auth/operation")
    @Operation(summary = "Auth operation", description = "Grant or revoke permission")
    public Result<Void> authOperation(
            @RequestBody @Validated NoteAuthDTO dto) {
        Long authUserId = SecurityUtils.getUserId();
        if (dto.accUserId() != null && dto.noteId() != null) {
            applicationService.grantPermission(dto, authUserId);
        }
        return Result.success();
    }

    @PostMapping("/auth/list")
    @Operation(summary = "Get auth list", description = "Get note permissions")
    public Result<List<NoteAuthResponseDTO>> getAuthList(
            @RequestBody NoteAuthDTO dto) {
        Long userId = SecurityUtils.getUserId();
        return Result.success(applicationService.getNotePermissions(dto.noteId(), userId));
    }

    // ==================== Record operations ====================

    @PostMapping("/record/list")
    @Operation(summary = "Get record list", description = "Get note operation records")
    public Result<List<NoteRecordDTO>> getRecordList(
            @RequestBody NoteAuthDTO dto) {
        Long userId = SecurityUtils.getUserId();
        return Result.success(applicationService.getNoteRecords(dto.noteId(), userId));
    }
}
