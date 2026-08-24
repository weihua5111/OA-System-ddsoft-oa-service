package org.flowengine.note.domain.model.note.repository;

import org.flowengine.note.domain.model.note.entity.NoteShare;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface for NoteShare domain entity
 */
public interface NoteShareRepository {

    NoteShare save(NoteShare share);
    Optional<NoteShare> findById(Long id);
    Optional<NoteShare> findByShareToken(String shareToken);
    List<NoteShare> findByNoteId(Long noteId);
    List<NoteShare> findByUserId(Long userId);
    void deleteById(Long id);
    void incrementViewCount(String shareToken);
}
