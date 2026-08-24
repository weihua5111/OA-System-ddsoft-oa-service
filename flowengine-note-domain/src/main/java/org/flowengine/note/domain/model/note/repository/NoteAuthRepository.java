package org.flowengine.note.domain.model.note.repository;

import org.flowengine.note.domain.model.note.entity.NoteAuth;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface for NoteAuth domain entity
 */
public interface NoteAuthRepository {

    NoteAuth save(NoteAuth auth);
    Optional<NoteAuth> findById(Long id);
    List<NoteAuth> findByNoteId(Long noteId);
    List<NoteAuth> findByAccUserId(Long accUserId);
    List<NoteAuth> findByNoteIdAndAccUserId(Long noteId, Long accUserId);
    void deleteById(Long id);
    void deleteByNoteIdAndAccUserId(Long noteId, Long accUserId);
}
