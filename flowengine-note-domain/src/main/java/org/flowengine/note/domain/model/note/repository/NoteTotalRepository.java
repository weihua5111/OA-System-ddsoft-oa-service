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
    List<NoteTotal> searchByKeyword(Long userId, String keyword);
    void toggleTop(Long id, Long userId);
    void toggleStar(Long id, Long userId);
    void restoreById(Long id, Long userId);
    void permanentDeleteById(Long id, Long userId);
}
