package org.flowengine.note.infrastructure.repository.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.note.domain.model.note.entity.NoteShare;
import org.flowengine.note.domain.model.note.repository.NoteShareRepository;
import org.flowengine.note.infrastructure.mapper.NoteShareMapper;
import org.flowengine.note.infrastructure.persistence.NoteSharePO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Implementation of NoteShareRepository
 */
@Repository
@RequiredArgsConstructor
public class NoteShareRepositoryImpl implements NoteShareRepository {

    private final NoteShareMapper mapper;

    private NoteShare toDomain(NoteSharePO po) {
        NoteShare entity = new NoteShare();
        entity.setId(po.getId());
        entity.setNoteId(po.getNoteId());
        entity.setNoteSharePeople(po.getNoteSharePeople());
        entity.setNoteShareObjType(po.getNoteShareObjType());
        entity.setNoteShareAuth(po.getNoteShareAuth());
        entity.setNoteAccAppUrl(po.getNoteAccAppUrl());
        entity.setNoteAccPcUrl(po.getNoteAccPcUrl());
        entity.setShareToken(po.getShareToken());
        entity.setExpireTime(po.getExpireTime());
        entity.setViewCount(po.getViewCount());
        entity.setCreateTime(po.getCreateTime());
        return entity;
    }

    private NoteSharePO toPO(NoteShare entity) {
        NoteSharePO po = new NoteSharePO();
        po.setId(entity.getId());
        po.setNoteId(entity.getNoteId());
        po.setNoteSharePeople(entity.getNoteSharePeople());
        po.setNoteShareObjType(entity.getNoteShareObjType());
        po.setNoteShareAuth(entity.getNoteShareAuth());
        po.setNoteAccAppUrl(entity.getNoteAccAppUrl());
        po.setNoteAccPcUrl(entity.getNoteAccPcUrl());
        po.setShareToken(entity.getShareToken());
        po.setExpireTime(entity.getExpireTime());
        po.setViewCount(entity.getViewCount());
        po.setCreateTime(entity.getCreateTime());
        return po;
    }

    @Override
    public NoteShare save(NoteShare share) {
        NoteSharePO po = toPO(share);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            mapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public Optional<NoteShare> findById(Long id) {
        NoteSharePO po = mapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public Optional<NoteShare> findByShareToken(String shareToken) {
        NoteSharePO po = mapper.selectByShareToken(shareToken);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<NoteShare> findByNoteId(Long noteId) {
        return mapper.selectByNoteId(noteId).stream().map(this::toDomain).toList();
    }

    @Override
    public List<NoteShare> findByUserId(Long userId) {
        return mapper.selectBySharePeople(userId.toString()).stream().map(this::toDomain).toList();
    }

    @Override
    public void deleteById(Long id) {
        mapper.deleteById(id);
    }

    @Override
    public void incrementViewCount(String shareToken) {
        mapper.incrementViewCount(shareToken);
    }
}
