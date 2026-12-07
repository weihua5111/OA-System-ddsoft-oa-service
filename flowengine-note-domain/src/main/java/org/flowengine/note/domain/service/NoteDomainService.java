package org.flowengine.note.domain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.note.domain.model.note.entity.*;
import org.flowengine.note.domain.model.note.repository.*;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Domain service for note business logic
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NoteDomainService {

    private final NoteTotalRepository noteTotalRepository;
    private final NoteLabelRepository noteLabelRepository;
    private final NoteShareRepository noteShareRepository;
    private final NoteAuthRepository noteAuthRepository;
    private final NoteRecordRepository noteRecordRepository;

    // ==================== NoteTotal operations ====================

    /**
     * Create a new note
     */
    public NoteTotal createNote(Long userId, String title, String content, String directory) {
        log.info("Creating note, userId={}, title={}", userId, title);
        NoteTotal note = new NoteTotal();
        note.setUserId(userId);
        note.setNoteTitle(title);
        note.setNoteContent(content);
        note.setNoteDirectory(directory);
        note.setNoteLabelType(NoteTotal.LABEL_TYPE_PRIVATE);
        note.setDelFlag(0);
        note.setCreateTime(LocalDateTime.now());
        note.setUpdateTime(LocalDateTime.now());
        return noteTotalRepository.save(note);
    }

    /**
     * Update note
     */
    public NoteTotal updateNote(Long noteId, String title, String content, String directory, Long userId) {
        log.info("Updating note, noteId={}, userId={}", noteId, userId);
        NoteTotal note = noteTotalRepository.findById(noteId)
                .orElseThrow(() -> new IllegalArgumentException("Note not found, id=" + noteId));
        // 归属校验：仅便签创建人可更新（R2-G 高危 IDOR）
        requireOwner(note, userId, "无权修改他人便签");
        note.setNoteTitle(title);
        note.setNoteContent(content);
        note.setNoteDirectory(directory);
        note.setUpdateBy(userId);
        note.setUpdateTime(LocalDateTime.now());
        return noteTotalRepository.save(note);
    }

    /**
     * Delete note (logical delete)
     */
    public void deleteNote(Long noteId, Long userId) {
        log.info("Deleting note, noteId={}, userId={}", noteId, userId);
        NoteTotal note = noteTotalRepository.findById(noteId)
                .orElseThrow(() -> new IllegalArgumentException("Note not found, id=" + noteId));
        // 归属校验：仅便签创建人可删除（R2-G 高危 IDOR）
        requireOwner(note, userId, "无权删除他人便签");
        noteTotalRepository.logicalDeleteById(noteId);
    }

    /**
     * Get note by ID（仅创建本人或已被授权用户可读）
     */
    public NoteTotal getNote(Long noteId, Long userId) {
        NoteTotal note = noteTotalRepository.findById(noteId)
                .orElseThrow(() -> new IllegalArgumentException("Note not found, id=" + noteId));
        if (!canAccess(note, userId)) {
            throw new SecurityException("无权查看该便签");
        }
        return note;
    }

    /**
     * Get user's notes
     */
    public List<NoteTotal> getUserNotes(Long userId) {
        return noteTotalRepository.findByUserIdAndDelFlag(userId, 0);
    }

    /**
     * Get logically deleted notes
     */
    public List<NoteTotal> getDeletedNotes(Long userId) {
        return noteTotalRepository.findByUserIdAndDelFlag(userId, 1);
    }

    /**
     * Search notes by keyword in title or content
     */
    public List<NoteTotal> searchNotes(Long userId, String keyword) {
        return noteTotalRepository.searchByKeyword(userId, keyword);
    }

    /**
     * Toggle pinned flag
     */
    public void toggleTop(Long noteId, Long userId) {
        requireActiveNote(noteId, userId, "无权置顶他人便签");
        noteTotalRepository.toggleTop(noteId, userId);
    }

    /**
     * Toggle starred flag
     */
    public void toggleStar(Long noteId, Long userId) {
        requireActiveNote(noteId, userId, "无权星标他人便签");
        noteTotalRepository.toggleStar(noteId, userId);
    }

    /**
     * Restore a logically deleted note
     */
    public void restoreNote(Long noteId, Long userId) {
        NoteTotal note = noteTotalRepository.findById(noteId)
                .orElseThrow(() -> new IllegalArgumentException("Note not found, id=" + noteId));
        requireOwner(note, userId, "无权恢复他人便签");
        noteTotalRepository.restoreById(noteId, userId);
    }

    /**
     * Permanently delete a note
     */
    public void permanentDeleteNote(Long noteId, Long userId) {
        NoteTotal note = noteTotalRepository.findById(noteId)
                .orElseThrow(() -> new IllegalArgumentException("Note not found, id=" + noteId));
        requireOwner(note, userId, "无权彻底删除他人便签");
        noteTotalRepository.permanentDeleteById(noteId, userId);
    }

    /**
     * Record view action
     */
    public void recordView(Long noteId, Long userId, String ip, String driver) {
        NoteRecord record = new NoteRecord();
        record.setNoteId(noteId);
        record.setUserId(userId);
        record.setAccIp(ip);
        record.setAccDriver(driver);
        record.setRecordType(NoteRecord.TYPE_VIEW);
        record.setRecordInfo("View note");
        record.setCreateTime(LocalDateTime.now());
        noteRecordRepository.save(record);
    }

    // ==================== NoteLabel operations ====================

    /**
     * Create label
     */
    public NoteLabel createLabel(Long userId, String labelName, String labelType) {
        log.info("Creating label, userId={}, labelName={}", userId, labelName);
        NoteLabel label = new NoteLabel();
        label.setUserId(userId);
        label.setNoteLabel(labelName);
        label.setNoteLabelType(labelType != null ? labelType : NoteLabel.LABEL_TYPE_PRIVATE);
        label.setCreateTime(LocalDateTime.now());
        return noteLabelRepository.save(label);
    }

    /**
     * Delete label
     */
    public void deleteLabel(Long labelId, Long userId) {
        log.info("Deleting label, labelId={}, userId={}", labelId, userId);
        NoteLabel label = noteLabelRepository.findById(labelId)
                .orElseThrow(() -> new IllegalArgumentException("Label not found, id=" + labelId));
        // 归属校验：仅标签创建人可删除（R2-G 中危 IDOR）
        if (label.getUserId() == null || !label.getUserId().equals(userId)) {
            throw new SecurityException("无权删除他人标签");
        }
        noteLabelRepository.deleteById(labelId);
    }

    /**
     * Get user labels
     */
    public List<NoteLabel> getUserLabels(Long userId) {
        return noteLabelRepository.findByUserId(userId);
    }

    // ==================== NoteShare operations ====================

    /**
     * Share note
     */
    public NoteShare shareNote(Long noteId, Long userId, String sharePeople,
                              String shareAuth, String objType) {
        log.info("Sharing note, noteId={}, userId={}, shareAuth={}", noteId, userId, shareAuth);
        NoteTotal note = noteTotalRepository.findById(noteId)
                .orElseThrow(() -> new IllegalArgumentException("Note not found, id=" + noteId));
        // 归属校验：仅便签创建人可发起分享（R2-G 中危越权授权）
        requireOwner(note, userId, "无权分享他人便签");
        NoteShare share = new NoteShare();
        share.setNoteId(noteId);
        share.setNoteSharePeople(sharePeople);
        share.setNoteShareAuth(shareAuth != null ? shareAuth : NoteShare.AUTH_READ);
        share.setNoteShareObjType(objType != null ? objType : NoteShare.OBJ_TYPE_USER);
        share.setShareToken(generateShareToken());
        share.setViewCount(0);
        share.setCreateTime(LocalDateTime.now());
        return noteShareRepository.save(share);
    }

    /**
     * Get share by token
     */
    public NoteShare getShareByToken(String token) {
        return noteShareRepository.findByShareToken(token)
                .orElseThrow(() -> new IllegalArgumentException("Share not found, token=" + token));
    }

    /**
     * Increment view count
     */
    public void incrementViewCount(String token) {
        noteShareRepository.incrementViewCount(token);
    }

    // ==================== NoteAuth operations ====================

    /**
     * Grant permission
     */
    public NoteAuth grantPermission(Long noteId, Long accUserId, String accType, Long authUserId) {
        log.info("Granting permission, noteId={}, accUserId={}, accType={}", noteId, accUserId, accType);
        NoteTotal note = noteTotalRepository.findById(noteId)
                .orElseThrow(() -> new IllegalArgumentException("Note not found, id=" + noteId));
        // 归属校验：仅便签创建人可为笔记授权（R2-G 中危越权授权）
        requireOwner(note, authUserId, "无权为他人便签授权");
        NoteAuth auth = new NoteAuth();
        auth.setNoteId(noteId);
        auth.setAccUserId(accUserId);
        auth.setAccType(accType);
        auth.setAuthUserId(authUserId);
        auth.setAuthType(NoteAuth.AUTH_TYPE_GRANT);
        auth.setCreateTime(LocalDateTime.now());
        return noteAuthRepository.save(auth);
    }

    /**
     * Revoke permission
     */
    public void revokePermission(Long noteId, Long accUserId) {
        log.info("Revoking permission, noteId={}, accUserId={}", noteId, accUserId);
        noteAuthRepository.deleteByNoteIdAndAccUserId(noteId, accUserId);
    }

    /**
     * Get permissions by note
     */
    public List<NoteAuth> getNotePermissions(Long noteId, Long userId) {
        NoteTotal note = noteTotalRepository.findById(noteId)
                .orElseThrow(() -> new IllegalArgumentException("Note not found, id=" + noteId));
        // 仅创建人或被授权人可查看授权名单（R2-G 中危 IDOR 读）
        if (!canAccess(note, userId)) {
            throw new SecurityException("无权查看该便签的授权名单");
        }
        return noteAuthRepository.findByNoteId(noteId);
    }

    // ==================== NoteRecord operations ====================

    /**
     * Get note records
     */
    public List<NoteRecord> getNoteRecords(Long noteId, Long userId) {
        NoteTotal note = noteTotalRepository.findById(noteId)
                .orElseThrow(() -> new IllegalArgumentException("Note not found, id=" + noteId));
        // 仅创建人或被授权人可查看操作记录（R2-G 中危 IDOR 读）
        if (!canAccess(note, userId)) {
            throw new SecurityException("无权查看该便签的操作记录");
        }
        return noteRecordRepository.findByNoteIdOrderByCreateTimeDesc(noteId);
    }

    /**
     * Record operation
     */
    public void recordOperation(Long noteId, Long userId, String recordType, 
                                String info, String ip, String driver) {
        NoteRecord record = new NoteRecord();
        record.setNoteId(noteId);
        record.setUserId(userId);
        record.setRecordType(recordType);
        record.setRecordInfo(info);
        record.setAccIp(ip);
        record.setAccDriver(driver);
        record.setCreateTime(LocalDateTime.now());
        noteRecordRepository.save(record);
    }

    // ==================== Helper methods ====================

    /**
     * 校验当前用户为便签创建人，否则拒绝
     */
    private void requireOwner(NoteTotal note, Long userId, String message) {
        if (note.getUserId() == null || !note.getUserId().equals(userId)) {
            throw new SecurityException(message);
        }
    }

    /**
     * 校验当前用户为便签创建人且便签未删除
     */
    private NoteTotal requireActiveNote(Long noteId, Long userId, String message) {
        NoteTotal note = noteTotalRepository.findById(noteId)
                .orElseThrow(() -> new IllegalArgumentException("Note not found, id=" + noteId));
        requireOwner(note, userId, message);
        if (note.getDelFlag() != null && note.getDelFlag() == 1) {
            throw new IllegalArgumentException("Note already deleted, id=" + noteId);
        }
        return note;
    }

    /**
     * 当前用户是否可访问便签：创建本人或已被授权用户
     */
    private boolean canAccess(NoteTotal note, Long userId) {
        if (note.getUserId() != null && note.getUserId().equals(userId)) {
            return true;
        }
        return userId != null
                && !noteAuthRepository.findByNoteIdAndAccUserId(note.getId(), userId).isEmpty();
    }

    private String generateShareToken() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
