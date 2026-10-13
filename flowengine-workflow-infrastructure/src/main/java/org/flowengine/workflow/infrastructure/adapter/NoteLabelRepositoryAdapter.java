package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.portal.NoteLabel;
import org.flowengine.workflow.domain.repository.NoteLabelRepository;
import org.flowengine.workflow.infrastructure.portal.mapper.NoteLabelMapper;
import org.flowengine.workflow.infrastructure.portal.persistence.NoteLabelPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 笔记标签仓储适配器实现（DDD Infrastructure 层）
 * 通过 NoteLabelMapper 操作 fe_note_label 表。
 * <p>
 * 20261013-A0-2 lane A 架构整改：application 层不再穿透 Mapper/PO。
 * <p>
 * <b>薄委托</b>：本类只做 PO ↔ 领域模型互转，SQL 过滤条件一字不加不减——
 * 含系统标签的 {@code user_id IS NULL} 与 {@code ORDER BY sort_order ASC} 全部留在 Mapper 里，
 * 避免同一条过滤口径出现两份实现后各自漂移。
 * <p>
 * 刻意不加 {@code @Primary}：本端口目前只有这一个实现，不需要用 @Primary 掩盖未来的多实现冲突。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class NoteLabelRepositoryAdapter implements NoteLabelRepository {

    private final NoteLabelMapper noteLabelMapper;

    @Override
    public NoteLabel insert(NoteLabel label) {
        NoteLabelPO po = convertToPO(label);
        // 20261013-A0-2 Mapper#insert 会把 MP ASSIGN_ID 生成的主键回填到 po 上，
        // 转回领域模型后返回，调用方才能拿到新增记录的 id
        noteLabelMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public List<NoteLabel> findByUserId(String userId) {
        return convertToDomainList(noteLabelMapper.selectByUserId(userId));
    }

    @Override
    public int countByUserIdAndName(String userId, String name) {
        return noteLabelMapper.countByUserIdAndName(userId, name);
    }

    @Override
    public int deleteByIdAndUserId(Long id, String userId) {
        return noteLabelMapper.deleteByIdAndUserId(id, userId);
    }

    /**
     * PO 转领域模型（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private NoteLabel convertToDomain(NoteLabelPO po) {
        if (po == null) {
            return null;
        }
        NoteLabel domain = new NoteLabel();
        domain.setId(po.getId());
        domain.setName(po.getName());
        domain.setColor(po.getColor());
        domain.setIcon(po.getIcon());
        domain.setUserId(po.getUserId());
        domain.setSortOrder(po.getSortOrder());
        domain.setUseCount(po.getUseCount());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateTime(po.getUpdateTime());
        return domain;
    }

    /**
     * 领域模型转 PO（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private NoteLabelPO convertToPO(NoteLabel domain) {
        if (domain == null) {
            return null;
        }
        NoteLabelPO po = new NoteLabelPO();
        po.setId(domain.getId());
        po.setName(domain.getName());
        po.setColor(domain.getColor());
        po.setIcon(domain.getIcon());
        po.setUserId(domain.getUserId());
        po.setSortOrder(domain.getSortOrder());
        po.setUseCount(domain.getUseCount());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateTime(domain.getUpdateTime());
        return po;
    }

    private List<NoteLabel> convertToDomainList(List<NoteLabelPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }
}
