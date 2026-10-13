package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.portal.NoteRecord;
import org.flowengine.workflow.domain.repository.NoteRecordRepository;
import org.flowengine.workflow.infrastructure.portal.mapper.NoteRecordMapper;
import org.flowengine.workflow.infrastructure.portal.persistence.NoteRecordPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 笔记操作记录仓储适配器实现（DDD Infrastructure 层）
 * 通过 NoteRecordMapper 操作 fe_note_record 表。
 * <p>
 * 20261013-A0-2 lane A 架构整改：application 层不再穿透 Mapper/PO。
 * <p>
 * <b>薄委托</b>：本类只做 PO ↔ 领域模型互转，SQL 过滤条件一字不加不减——
 * {@code ORDER BY create_time DESC LIMIT n} 全部留在 Mapper 里，
 * 避免同一条过滤口径出现两份实现后各自漂移。
 * <p>
 * 刻意不加 {@code @Primary}：本端口目前只有这一个实现，不需要用 @Primary 掩盖未来的多实现冲突。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class NoteRecordRepositoryAdapter implements NoteRecordRepository {

    private final NoteRecordMapper noteRecordMapper;

    @Override
    public NoteRecord insert(NoteRecord record) {
        NoteRecordPO po = convertToPO(record);
        // 20261013-A0-2 Mapper#insert 会把 MP ASSIGN_ID 生成的主键回填到 po 上，
        // 转回领域模型后返回，与 Mapper#insert 的"回填到入参"语义等价且更显式
        noteRecordMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public List<NoteRecord> findByNoteId(Long noteId, int limit) {
        return convertToDomainList(noteRecordMapper.selectByNoteId(noteId, limit));
    }

    /**
     * PO 转领域模型（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private NoteRecord convertToDomain(NoteRecordPO po) {
        if (po == null) {
            return null;
        }
        NoteRecord domain = new NoteRecord();
        domain.setId(po.getId());
        domain.setNoteId(po.getNoteId());
        domain.setOperateType(po.getOperateType());
        domain.setOperateDesc(po.getOperateDesc());
        domain.setOperateDetail(po.getOperateDetail());
        domain.setOperateBy(po.getOperateBy());
        domain.setOperateName(po.getOperateName());
        domain.setOperateIp(po.getOperateIp());
        domain.setCreateTime(po.getCreateTime());
        return domain;
    }

    /**
     * 领域模型转 PO（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private NoteRecordPO convertToPO(NoteRecord domain) {
        if (domain == null) {
            return null;
        }
        NoteRecordPO po = new NoteRecordPO();
        po.setId(domain.getId());
        po.setNoteId(domain.getNoteId());
        po.setOperateType(domain.getOperateType());
        po.setOperateDesc(domain.getOperateDesc());
        po.setOperateDetail(domain.getOperateDetail());
        po.setOperateBy(domain.getOperateBy());
        po.setOperateName(domain.getOperateName());
        po.setOperateIp(domain.getOperateIp());
        po.setCreateTime(domain.getCreateTime());
        return po;
    }

    private List<NoteRecord> convertToDomainList(List<NoteRecordPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }
}
