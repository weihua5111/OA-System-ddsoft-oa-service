package org.flowengine.note.domain.model.note.repository;

import org.flowengine.note.domain.model.note.entity.NoteRecord;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface for NoteRecord domain entity
 */
public interface NoteRecordRepository {

    NoteRecord save(NoteRecord record);
    Optional<NoteRecord> findById(Long id);
    List<NoteRecord> findByNoteId(Long noteId);
    List<NoteRecord> findByUserId(Long userId);
    List<NoteRecord> findByNoteIdOrderByCreateTimeDesc(Long noteId);
    long countByNoteId(Long noteId);
}
