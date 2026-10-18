package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.portal.NoteShare;
import org.flowengine.workflow.domain.repository.NoteShareRepository;
import org.flowengine.workflow.infrastructure.portal.mapper.NoteShareMapper;
import org.flowengine.workflow.infrastructure.portal.persistence.NoteSharePO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 笔记分享仓储适配器实现（DDD Infrastructure 层）
 * 通过 NoteShareMapper 操作 fe_note_share 表。
 * <p>
 * 20261013-A0-2 lane A 架构整改：application 层不再穿透 Mapper/PO。
 * <p>
 * <b>薄委托</b>：本类只做 PO ↔ 领域模型互转，SQL 过滤条件一字不加不减——
 * {@code enabled = 1}、{@code ORDER BY create_time DESC} 全部留在 Mapper 里，
 * 避免同一条过滤口径出现两份实现后各自漂移。
 * <p>
 * 刻意不加 {@code @Primary}：本端口目前只有这一个实现，不需要用 @Primary 掩盖未来的多实现冲突。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class NoteShareRepositoryAdapter implements NoteShareRepository {

    private final NoteShareMapper noteShareMapper;

    @Override
    public NoteShare insert(NoteShare share) {
        NoteSharePO po = convertToPO(share);
        // 20261013-A0-2 Mapper#insert 会把 MP ASSIGN_ID 生成的主键回填到 po 上，
        // 转回领域模型后返回，与 Mapper#insert 的"回填到入参"语义等价且更显式
        noteShareMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public int disable(Long id) {
        return noteShareMapper.disable(id);
    }

    @Override
    public int incrementAccessTimes(Long id) {
        // 20261013-A0-2 保持 Mapper 里的 access_times = access_times + 1 数据库侧自增，
        // 不上提为"先查再+1再写"，否则并发访问会丢更新
        return noteShareMapper.incrementAccessTimes(id);
    }

    @Override
    public List<NoteShare> findByNoteId(Long noteId) {
        return convertToDomainList(noteShareMapper.selectByNoteId(noteId));
    }

    @Override
    public Optional<NoteShare> findByShareCode(String shareCode) {
        return Optional.ofNullable(convertToDomain(noteShareMapper.selectByShareCode(shareCode)));
    }

    @Override
    public Optional<NoteShare> findById(Long id) {
        return Optional.ofNullable(convertToDomain(noteShareMapper.selectById(id)));
    }

    /**
     * PO 转领域模型（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private NoteShare convertToDomain(NoteSharePO po) {
        if (po == null) {
            return null;
        }
        NoteShare domain = new NoteShare();
        domain.setId(po.getId());
        domain.setNoteId(po.getNoteId());
        domain.setShareCode(po.getShareCode());
        domain.setShareTitle(po.getShareTitle());
        domain.setShareType(po.getShareType());
        domain.setShareScope(po.getShareScope());
        domain.setAccessPassword(po.getAccessPassword());
        domain.setExpireType(po.getExpireType());
        domain.setExpireValue(po.getExpireValue());
        domain.setMaxAccessTimes(po.getMaxAccessTimes());
        domain.setAccessTimes(po.getAccessTimes());
        domain.setShareBy(po.getShareBy());
        domain.setShareTo(po.getShareTo());
        domain.setEnabled(po.getEnabled());
        domain.setExpireTime(po.getExpireTime());
        domain.setCreateTime(po.getCreateTime());
        return domain;
    }

    /**
     * 领域模型转 PO（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private NoteSharePO convertToPO(NoteShare domain) {
        if (domain == null) {
            return null;
        }
        NoteSharePO po = new NoteSharePO();
        po.setId(domain.getId());
        po.setNoteId(domain.getNoteId());
        po.setShareCode(domain.getShareCode());
        po.setShareTitle(domain.getShareTitle());
        po.setShareType(domain.getShareType());
        po.setShareScope(domain.getShareScope());
        po.setAccessPassword(domain.getAccessPassword());
        po.setExpireType(domain.getExpireType());
        po.setExpireValue(domain.getExpireValue());
        po.setMaxAccessTimes(domain.getMaxAccessTimes());
        po.setAccessTimes(domain.getAccessTimes());
        po.setShareBy(domain.getShareBy());
        po.setShareTo(domain.getShareTo());
        po.setEnabled(domain.getEnabled());
        po.setExpireTime(domain.getExpireTime());
        po.setCreateTime(domain.getCreateTime());
        return po;
    }

    private List<NoteShare> convertToDomainList(List<NoteSharePO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }
}
