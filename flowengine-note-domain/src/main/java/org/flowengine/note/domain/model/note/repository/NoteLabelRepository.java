package org.flowengine.note.domain.model.note.repository;

import org.flowengine.note.domain.model.note.entity.NoteLabel;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface for NoteLabel domain entity
 */
public interface NoteLabelRepository {

    NoteLabel save(NoteLabel label);
    Optional<NoteLabel> findById(Long id);
    List<NoteLabel> findByUserId(Long userId);
    List<NoteLabel> findByUserIdAndLabelType(Long userId, String labelType);
    void deleteById(Long id);
    long countByUserId(Long userId);
}
