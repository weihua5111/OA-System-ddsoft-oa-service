package org.flowengine.note.infrastructure.repository.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.note.domain.model.note.entity.NoteRecord;
import org.flowengine.note.domain.model.note.repository.NoteRecordRepository;
import org.flowengine.note.infrastructure.mapper.NoteRecordMapper;
import org.flowengine.note.infrastructure.persistence.NoteRecordPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Implementation of NoteRecordRepository
 */
@Repository
@RequiredArgsConstructor
public class NoteRecordRepositoryImpl implements NoteRecordRepository {

    private final NoteRecordMapper mapper;

    private NoteRecord toDomain(NoteRecordPO po) {
        NoteRecord entity = new NoteRecord();
        entity.setId(po.getId());
        entity.setNoteId(po.getNoteId());
        entity.setAccDriver(po.getAccDriver());
        entity.setAccIp(po.getAccIp());
        entity.setRecordType(po.getRecordType());
        entity.setRecordInfo(po.getRecordInfo());
        entity.setUserId(po.getUserId());
        entity.setCreateTime(po.getCreateTime());
        return entity;
    }

    private NoteRecordPO toPO(NoteRecord entity) {
        NoteRecordPO po = new NoteRecordPO();
        po.setId(entity.getId());
        po.setNoteId(entity.getNoteId());
        po.setAccDriver(entity.getAccDriver());
        po.setAccIp(entity.getAccIp());
        po.setRecordType(entity.getRecordType());
        po.setRecordInfo(entity.getRecordInfo());
        po.setUserId(entity.getUserId());
        po.setCreateTime(entity.getCreateTime());
        return po;
    }

    @Override
    public NoteRecord save(NoteRecord record) {
        NoteRecordPO po = toPO(record);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            mapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public Optional<NoteRecord> findById(Long id) {
        NoteRecordPO po = mapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<NoteRecord> findByNoteId(Long noteId) {
        return mapper.selectByNoteId(noteId).stream().map(this::toDomain).toList();
    }

    @Override
    public List<NoteRecord> findByUserId(Long userId) {
        return mapper.selectByUserId(userId).stream().map(this::toDomain).toList();
    }

    @Override
    public List<NoteRecord> findByNoteIdOrderByCreateTimeDesc(Long noteId) {
        return mapper.selectByNoteIdOrderByCreateTimeDesc(noteId).stream().map(this::toDomain).toList();
    }

    @Override
    public long countByNoteId(Long noteId) {
        return mapper.countByNoteId(noteId);
    }
}
