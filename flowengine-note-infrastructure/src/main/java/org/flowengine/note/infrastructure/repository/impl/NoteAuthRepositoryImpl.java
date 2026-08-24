package org.flowengine.note.infrastructure.repository.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.note.domain.model.note.entity.NoteAuth;
import org.flowengine.note.domain.model.note.repository.NoteAuthRepository;
import org.flowengine.note.infrastructure.mapper.NoteAuthMapper;
import org.flowengine.note.infrastructure.persistence.NoteAuthPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Implementation of NoteAuthRepository
 */
@Repository
@RequiredArgsConstructor
public class NoteAuthRepositoryImpl implements NoteAuthRepository {

    private final NoteAuthMapper mapper;

    private NoteAuth toDomain(NoteAuthPO po) {
        NoteAuth entity = new NoteAuth();
        entity.setId(po.getId());
        entity.setNoteId(po.getNoteId());
        entity.setAccUserId(po.getAccUserId());
        entity.setAccType(po.getAccType());
        entity.setAuthUserId(po.getAuthUserId());
        entity.setAuthType(po.getAuthType());
        entity.setCreateTime(po.getCreateTime());
        return entity;
    }

    private NoteAuthPO toPO(NoteAuth entity) {
        NoteAuthPO po = new NoteAuthPO();
        po.setId(entity.getId());
        po.setNoteId(entity.getNoteId());
        po.setAccUserId(entity.getAccUserId());
        po.setAccType(entity.getAccType());
        po.setAuthUserId(entity.getAuthUserId());
        po.setAuthType(entity.getAuthType());
        po.setCreateTime(entity.getCreateTime());
        return po;
    }

    @Override
    public NoteAuth save(NoteAuth auth) {
        NoteAuthPO po = toPO(auth);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            mapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public Optional<NoteAuth> findById(Long id) {
        NoteAuthPO po = mapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<NoteAuth> findByNoteId(Long noteId) {
        return mapper.selectByNoteId(noteId).stream().map(this::toDomain).toList();
    }

    @Override
    public List<NoteAuth> findByAccUserId(Long accUserId) {
        return mapper.selectByAccUserId(accUserId).stream().map(this::toDomain).toList();
    }

    @Override
    public List<NoteAuth> findByNoteIdAndAccUserId(Long noteId, Long accUserId) {
        return mapper.selectByNoteIdAndAccUserId(noteId, accUserId).stream().map(this::toDomain).toList();
    }

    @Override
    public void deleteById(Long id) {
        mapper.deleteById(id);
    }

    @Override
    public void deleteByNoteIdAndAccUserId(Long noteId, Long accUserId) {
        mapper.deleteByNoteIdAndAccUserId(noteId, accUserId);
    }
}
