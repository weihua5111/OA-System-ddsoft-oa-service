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
        noteTotalRepository.logicalDeleteById(noteId);
    }

    /**
     * Get note by ID
     */
    public NoteTotal getNote(Long noteId) {
        return noteTotalRepository.findById(noteId)
                .orElseThrow(() -> new IllegalArgumentException("Note not found, id=" + noteId));
    }

    /**
     * Get user's notes
     */
    public List<NoteTotal> getUserNotes(Long userId) {
        return noteTotalRepository.findByUserIdAndDelFlag(userId, 0);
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
    public void deleteLabel(Long labelId) {
        log.info("Deleting label, labelId={}", labelId);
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
    public List<NoteAuth> getNotePermissions(Long noteId) {
        return noteAuthRepository.findByNoteId(noteId);
    }

    // ==================== NoteRecord operations ====================

    /**
     * Get note records
     */
    public List<NoteRecord> getNoteRecords(Long noteId) {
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

    private String generateShareToken() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
