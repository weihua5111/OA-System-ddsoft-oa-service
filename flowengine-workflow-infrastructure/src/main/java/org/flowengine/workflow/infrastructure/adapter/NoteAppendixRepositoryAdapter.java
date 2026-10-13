package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.portal.NoteAppendix;
import org.flowengine.workflow.domain.repository.NoteAppendixRepository;
import org.flowengine.workflow.infrastructure.portal.mapper.NoteAppendixMapper;
import org.flowengine.workflow.infrastructure.portal.persistence.NoteAppendixPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 笔记附件仓储适配器实现（DDD Infrastructure 层）
 * 通过 NoteAppendixMapper 操作 fe_note_appendix 表。
 * <p>
 * 20261013-A0-2 lane A 架构整改：application 层不再穿透 Mapper/PO。
 * <p>
 * <b>薄委托</b>：本类只做 PO ↔ 领域模型互转，SQL 过滤条件一字不加不减——
 * {@code ORDER BY sort_order ASC, id ASC} 全部留在 Mapper 里，
 * 避免同一条过滤口径出现两份实现后各自漂移。
 * <p>
 * 刻意不加 {@code @Primary}：本端口目前只有这一个实现，不需要用 @Primary 掩盖未来的多实现冲突。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class NoteAppendixRepositoryAdapter implements NoteAppendixRepository {

    private final NoteAppendixMapper noteAppendixMapper;

    @Override
    public NoteAppendix insert(NoteAppendix appendix) {
        NoteAppendixPO po = convertToPO(appendix);
        // 20261013-A0-2 Mapper#insert 会把 MP ASSIGN_ID 生成的主键回填到 po 上，
        // 转回领域模型后返回，调用方才能拿到新增记录的 id
        noteAppendixMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public int updateSortOrder(Long id, Integer sortOrder, String operator) {
        return noteAppendixMapper.updateSortOrder(id, sortOrder, operator);
    }

    @Override
    public Optional<NoteAppendix> findByIdAndNoteId(Long id, Long noteId) {
        return Optional.ofNullable(convertToDomain(noteAppendixMapper.selectByIdAndNoteId(id, noteId)));
    }

    @Override
    public List<NoteAppendix> findByNoteId(Long noteId) {
        return convertToDomainList(noteAppendixMapper.selectByNoteId(noteId));
    }

    @Override
    public int deleteByIdAndNoteId(Long id, Long noteId) {
        return noteAppendixMapper.deleteByIdAndNoteId(id, noteId);
    }

    @Override
    public boolean existsByNoteIdAndFileId(Long noteId, Long fileId) {
        // 20261013-A0-2 Mapper 返回 COUNT(*)，这里只收敛成 boolean，口径不变
        return noteAppendixMapper.existsByNoteIdAndFileId(noteId, fileId) > 0;
    }

    /**
     * PO 转领域模型（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private NoteAppendix convertToDomain(NoteAppendixPO po) {
        if (po == null) {
            return null;
        }
        NoteAppendix domain = new NoteAppendix();
        domain.setId(po.getId());
        domain.setNoteId(po.getNoteId());
        domain.setFileId(po.getFileId());
        domain.setFileName(po.getFileName());
        domain.setFileSize(po.getFileSize());
        domain.setFileType(po.getFileType());
        domain.setFileUrl(po.getFileUrl());
        domain.setFileExt(po.getFileExt());
        domain.setSortOrder(po.getSortOrder());
        domain.setRemark(po.getRemark());
        domain.setCreateBy(po.getCreateBy());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateBy(po.getUpdateBy());
        domain.setUpdateTime(po.getUpdateTime());
        return domain;
    }

    /**
     * 领域模型转 PO（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private NoteAppendixPO convertToPO(NoteAppendix domain) {
        if (domain == null) {
            return null;
        }
        NoteAppendixPO po = new NoteAppendixPO();
        po.setId(domain.getId());
        po.setNoteId(domain.getNoteId());
        po.setFileId(domain.getFileId());
        po.setFileName(domain.getFileName());
        po.setFileSize(domain.getFileSize());
        po.setFileType(domain.getFileType());
        po.setFileUrl(domain.getFileUrl());
        po.setFileExt(domain.getFileExt());
        po.setSortOrder(domain.getSortOrder());
        po.setRemark(domain.getRemark());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        return po;
    }

    private List<NoteAppendix> convertToDomainList(List<NoteAppendixPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }
}
