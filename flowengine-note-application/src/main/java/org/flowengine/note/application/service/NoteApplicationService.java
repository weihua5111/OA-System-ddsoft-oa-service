package org.flowengine.note.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.note.application.dto.*;
import org.flowengine.note.domain.model.note.entity.*;
import org.flowengine.note.domain.service.NoteDomainService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Application service for note operations
 */
@Slf4j
@Service("noteNoteApplicationService")
@RequiredArgsConstructor
public class NoteApplicationService {

    private final NoteDomainService domainService;

    // ==================== Note operations ====================

    /**
     * Create note
     */
    @Transactional
    public NoteDTO createNote(NoteSaveDTO dto, Long userId) {
        log.info("Creating note, userId={}, title={}", userId, dto.noteTitle());
        NoteTotal entity = domainService.createNote(
            userId, dto.noteTitle(), dto.noteContent(), dto.noteDirectory()
        );
        return toNoteDTO(entity);
    }

    /**
     * Update note
     */
    @Transactional
    public NoteDTO updateNote(NoteSaveDTO dto, Long userId) {
        log.info("Updating note, id={}, userId={}", dto.id(), userId);
        NoteTotal entity = domainService.updateNote(
            dto.id(), dto.noteTitle(), dto.noteContent(), dto.noteDirectory(), userId
        );
        return toNoteDTO(entity);
    }

    /**
     * Delete note
     */
    @Transactional
    public void deleteNote(Long noteId, Long userId) {
        log.info("Deleting note, id={}, userId={}", noteId, userId);
        domainService.deleteNote(noteId, userId);
    }

    /**
     * Get note by ID
     */
    @Transactional(readOnly = true)
    public NoteDTO getNote(Long noteId, Long userId) {
        NoteTotal entity = domainService.getNote(noteId, userId);
        return toNoteDTO(entity);
    }

    /**
     * Get user's notes
     */
    @Transactional(readOnly = true)
    public List<NoteDTO> getUserNotes(Long userId) {
        List<NoteTotal> notes = domainService.getUserNotes(userId);
        return notes.stream().map(this::toNoteDTO).toList();
    }

    /**
     * Get logically deleted notes
     */
    @Transactional(readOnly = true)
    public List<NoteDTO> getDeletedNotes(Long userId) {
        return domainService.getDeletedNotes(userId).stream().map(this::toNoteDTO).toList();
    }

    /**
     * Search notes by keyword
     */
    @Transactional(readOnly = true)
    public List<NoteDTO> searchNotes(Long userId, String keyword) {
        return domainService.searchNotes(userId, keyword).stream().map(this::toNoteDTO).toList();
    }

    /**
     * Toggle pinned flag
     */
    @Transactional
    public void toggleTop(Long noteId, Long userId) {
        domainService.toggleTop(noteId, userId);
    }

    /**
     * Toggle starred flag
     */
    @Transactional
    public void toggleStar(Long noteId, Long userId) {
        domainService.toggleStar(noteId, userId);
    }

    /**
     * Restore a logically deleted note
     */
    @Transactional
    public void restoreNote(Long noteId, Long userId) {
        domainService.restoreNote(noteId, userId);
    }

    /**
     * Permanently delete a note
     */
    @Transactional
    public void permanentDeleteNote(Long noteId, Long userId) {
        domainService.permanentDeleteNote(noteId, userId);
    }

    // ==================== Label operations ====================

    /**
     * Create label
     */
    @Transactional
    public NoteLabelDTO createLabel(NoteLabelSaveDTO dto, Long userId) {
        if (dto.noteLabel() == null || dto.noteLabel().isBlank()) {
            throw new IllegalArgumentException("Label name cannot be blank");
        }
        if (dto.noteLabel().length() > 100) {
            throw new IllegalArgumentException("Label name cannot exceed 100 characters");
        }
        log.info("Creating label, userId={}, labelName={}", userId, dto.noteLabel());
        NoteLabel entity = domainService.createLabel(
            userId, dto.noteLabel(), dto.noteLabelType()
        );
        return toLabelDTO(entity);
    }

    /**
     * Delete label
     */
    @Transactional
    public void deleteLabel(Long labelId, Long userId) {
        log.info("Deleting label, id={}, userId={}", labelId, userId);
        domainService.deleteLabel(labelId, userId);
    }

    /**
     * Get user labels
     */
    @Transactional(readOnly = true)
    public List<NoteLabelDTO> getUserLabels(Long userId) {
        List<NoteLabel> labels = domainService.getUserLabels(userId);
        return labels.stream().map(this::toLabelDTO).toList();
    }

    // ==================== Share operations ====================

    /**
     * Share note
     */
    @Transactional
    public NoteShareResponseDTO shareNote(NoteShareDTO dto, Long userId) {
        log.info("Sharing note, noteId={}, userId={}", dto.noteId(), userId);
        NoteShare entity = domainService.shareNote(
            dto.noteId(), userId, dto.noteSharePeople(), dto.noteShareAuth(), dto.noteShareObjType()
        );
        return toShareResponseDTO(entity);
    }

    /**
     * Get share by token
     */
    @Transactional(readOnly = true)
    public NoteShareResponseDTO getShareByToken(String token) {
        NoteShare entity = domainService.getShareByToken(token);
        domainService.incrementViewCount(token);
        return toShareResponseDTO(entity);
    }

    // ==================== Auth operations ====================

    /**
     * Grant permission
     */
    @Transactional
    public NoteAuthResponseDTO grantPermission(NoteAuthDTO dto, Long authUserId) {
        log.info("Granting permission, noteId={}, accUserId={}", dto.noteId(), dto.accUserId());
        NoteAuth entity = domainService.grantPermission(
            dto.noteId(), dto.accUserId(), dto.accType(), authUserId
        );
        return toAuthResponseDTO(entity);
    }

    /**
     * Revoke permission
     */
    @Transactional
    public void revokePermission(Long noteId, Long accUserId) {
        log.info("Revoking permission, noteId={}, accUserId={}", noteId, accUserId);
        domainService.revokePermission(noteId, accUserId);
    }

    /**
     * Get note permissions
     */
    @Transactional(readOnly = true)
    public List<NoteAuthResponseDTO> getNotePermissions(Long noteId, Long userId) {
        List<NoteAuth> auths = domainService.getNotePermissions(noteId, userId);
        return auths.stream().map(this::toAuthResponseDTO).toList();
    }

    // ==================== Record operations ====================

    /**
     * Get note records
     */
    @Transactional(readOnly = true)
    public List<NoteRecordDTO> getNoteRecords(Long noteId, Long userId) {
        List<NoteRecord> records = domainService.getNoteRecords(noteId, userId);
        return records.stream().map(this::toRecordDTO).toList();
    }

    // ==================== Converter methods ====================

    private NoteDTO toNoteDTO(NoteTotal entity) {
        return new NoteDTO(
            entity.getId(),
            entity.getUserId(),
            entity.getNoteContent(),
            entity.getNoteDirectory(),
            entity.getNoteLabel(),
            entity.getNoteTitle(),
            entity.getNoteLabelType(),
            entity.getNoteParentId(),
            entity.getNoteSort(),
            entity.getNoteShareUser(),
            entity.getCreateBy(),
            entity.getCreateTime(),
            entity.getUpdateBy(),
            entity.getUpdateTime(),
            entity.getIsTop(),
            entity.getIsStar()
        );
    }

    private NoteLabelDTO toLabelDTO(NoteLabel entity) {
        return new NoteLabelDTO(
            entity.getId(),
            entity.getUserId(),
            entity.getNoteLabel(),
            entity.getNoteLabelType(),
            entity.getCreateTime()
        );
    }

    private NoteShareResponseDTO toShareResponseDTO(NoteShare entity) {
        return new NoteShareResponseDTO(
            entity.getId(),
            entity.getNoteId(),
            entity.getNoteSharePeople(),
            entity.getNoteShareAuth(),
            entity.getNoteShareObjType(),
            entity.getNoteAccAppUrl(),
            entity.getNoteAccPcUrl(),
            entity.getShareToken(),
            entity.getExpireTime(),
            entity.getViewCount(),
            entity.getCreateTime()
        );
    }

    private NoteAuthResponseDTO toAuthResponseDTO(NoteAuth entity) {
        return new NoteAuthResponseDTO(
            entity.getId(),
            entity.getNoteId(),
            entity.getAccUserId(),
            entity.getAccType(),
            entity.getAuthUserId(),
            entity.getAuthType(),
            entity.getCreateTime()
        );
    }

    private NoteRecordDTO toRecordDTO(NoteRecord entity) {
        return new NoteRecordDTO(
            entity.getId(),
            entity.getNoteId(),
            entity.getAccDriver(),
            entity.getAccIp(),
            entity.getRecordType(),
            entity.getRecordInfo(),
            entity.getUserId(),
            entity.getCreateTime()
        );
    }
}

