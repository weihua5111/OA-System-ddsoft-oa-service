package org.flowengine.note.domain.model.note.repository;

import org.flowengine.note.domain.model.note.entity.NoteTotal;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface for NoteTotal domain entity
 */
public interface NoteTotalRepository {

    NoteTotal save(NoteTotal note);
    Optional<NoteTotal> findById(Long id);
    List<NoteTotal> findByUserId(Long userId);
    List<NoteTotal> findByUserIdAndDelFlag(Long userId, Integer delFlag);
    void logicalDeleteById(Long id);
    long countByUserId(Long userId);
}
