package org.flowengine.note.infrastructure.repository.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.note.domain.model.note.entity.NoteLabel;
import org.flowengine.note.domain.model.note.repository.NoteLabelRepository;
import org.flowengine.note.infrastructure.mapper.NoteLabelMapper;
import org.flowengine.note.infrastructure.persistence.NoteLabelPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Implementation of NoteLabelRepository
 */
@Repository
@RequiredArgsConstructor
public class NoteLabelRepositoryImpl implements NoteLabelRepository {

    private final NoteLabelMapper mapper;

    private NoteLabel toDomain(NoteLabelPO po) {
        NoteLabel entity = new NoteLabel();
        entity.setId(po.getId());
        entity.setUserId(po.getUserId());
        entity.setNoteLabel(po.getNoteLabel());
        entity.setNoteLabelType(po.getNoteLabelType());
        entity.setCreateTime(po.getCreateTime());
        return entity;
    }

    private NoteLabelPO toPO(NoteLabel entity) {
        NoteLabelPO po = new NoteLabelPO();
        po.setId(entity.getId());
        po.setUserId(entity.getUserId());
        po.setNoteLabel(entity.getNoteLabel());
        po.setNoteLabelType(entity.getNoteLabelType());
        po.setCreateTime(entity.getCreateTime());
        return po;
    }

    @Override
    public NoteLabel save(NoteLabel label) {
        NoteLabelPO po = toPO(label);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            mapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public Optional<NoteLabel> findById(Long id) {
        NoteLabelPO po = mapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<NoteLabel> findByUserId(Long userId) {
        return mapper.selectByUserId(userId).stream().map(this::toDomain).toList();
    }

    @Override
    public List<NoteLabel> findByUserIdAndLabelType(Long userId, String labelType) {
        return mapper.selectByUserIdAndLabelType(userId, labelType).stream().map(this::toDomain).toList();
    }

    @Override
    public void deleteById(Long id) {
        mapper.deleteById(id);
    }

    @Override
    public long countByUserId(Long userId) {
        return mapper.countByUserId(userId);
    }
}
