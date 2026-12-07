package org.flowengine.note.infrastructure.repository.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.note.domain.model.note.entity.NoteTotal;
import org.flowengine.note.domain.model.note.repository.NoteTotalRepository;
import org.flowengine.note.infrastructure.mapper.NoteTotalMapper;
import org.flowengine.note.infrastructure.persistence.NoteTotalPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Implementation of NoteTotalRepository
 */
@Repository
@RequiredArgsConstructor
public class NoteTotalRepositoryImpl implements NoteTotalRepository {

    private final NoteTotalMapper mapper;

    private NoteTotal toDomain(NoteTotalPO po) {
        NoteTotal entity = new NoteTotal();
        entity.setId(po.getId());
        entity.setUserId(po.getUserId());
        entity.setNoteContent(po.getNoteContent());
        entity.setNoteDirectory(po.getNoteDirectory());
        entity.setNoteLabel(po.getNoteLabel());
        entity.setNoteTitle(po.getNoteTitle());
        entity.setNoteLabelType(po.getNoteLabelType());
        entity.setNoteParentId(po.getNoteParentId());
        entity.setNoteSort(po.getNoteSort());
        entity.setNoteShareUser(po.getNoteShareUser());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setIsTop(po.getIsTop());
        entity.setIsStar(po.getIsStar());
        return entity;
    }

    private NoteTotalPO toPO(NoteTotal entity) {
        NoteTotalPO po = new NoteTotalPO();
        po.setId(entity.getId());
        po.setUserId(entity.getUserId());
        po.setNoteContent(entity.getNoteContent());
        po.setNoteDirectory(entity.getNoteDirectory());
        po.setNoteLabel(entity.getNoteLabel());
        po.setNoteTitle(entity.getNoteTitle());
        po.setNoteLabelType(entity.getNoteLabelType());
        po.setNoteParentId(entity.getNoteParentId());
        po.setNoteSort(entity.getNoteSort());
        po.setNoteShareUser(entity.getNoteShareUser());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        po.setIsTop(entity.getIsTop());
        po.setIsStar(entity.getIsStar());
        return po;
    }

    @Override
    public NoteTotal save(NoteTotal note) {
        NoteTotalPO po = toPO(note);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            mapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public Optional<NoteTotal> findById(Long id) {
        NoteTotalPO po = mapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<NoteTotal> findByUserId(Long userId) {
        return mapper.selectByUserId(userId).stream().map(this::toDomain).toList();
    }

    @Override
    public List<NoteTotal> findByUserIdAndDelFlag(Long userId, Integer delFlag) {
        return mapper.selectByUserIdAndDelFlag(userId, delFlag).stream().map(this::toDomain).toList();
    }

    @Override
    public void logicalDeleteById(Long id) {
        mapper.logicalDeleteById(id);
    }

    @Override
    public long countByUserId(Long userId) {
        return mapper.countByUserId(userId);
    }

    @Override
    public List<NoteTotal> searchByKeyword(Long userId, String keyword) {
        return mapper.searchByKeyword(userId, keyword).stream().map(this::toDomain).toList();
    }

    @Override
    public void toggleTop(Long id, Long userId) {
        mapper.toggleTop(id, userId);
    }

    @Override
    public void toggleStar(Long id, Long userId) {
        mapper.toggleStar(id, userId);
    }

    @Override
    public void restoreById(Long id, Long userId) {
        mapper.restoreById(id, userId);
    }

    @Override
    public void permanentDeleteById(Long id, Long userId) {
        mapper.permanentDeleteById(id, userId);
    }
}
