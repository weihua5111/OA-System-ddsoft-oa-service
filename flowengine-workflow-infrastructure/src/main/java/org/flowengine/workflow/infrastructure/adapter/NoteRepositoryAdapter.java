package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.portal.Note;
import org.flowengine.workflow.domain.repository.NoteRepository;
import org.flowengine.workflow.infrastructure.portal.mapper.NoteMapper;
import org.flowengine.workflow.infrastructure.portal.persistence.NotePO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 笔记仓储适配器实现（DDD Infrastructure 层）
 * 通过 NoteMapper 操作 fe_note 表。
 * <p>
 * 20261013-A0-2 lane A 架构整改：application 层不再穿透 Mapper/PO。
 * <p>
 * <b>薄委托</b>：本类只做 PO ↔ 领域模型互转，SQL 过滤条件一字不加不减——
 * {@code del_flag = 0}、{@code ORDER BY is_top DESC, update_time DESC}、
 * {@code LIMIT/OFFSET} 全部留在 Mapper 里，避免同一条过滤口径出现两份实现后各自漂移。
 * <p>
 * 刻意不加 {@code @Primary}：本端口目前只有这一个实现，不需要用 @Primary 掩盖未来的多实现冲突。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class NoteRepositoryAdapter implements NoteRepository {

    private final NoteMapper noteMapper;

    @Override
    public Note insert(Note note) {
        NotePO po = convertToPO(note);
        // 20261013-A0-2 Mapper#insert 会把 MP ASSIGN_ID 生成的主键回填到 po 上，
        // 转回领域模型后返回，调用方才能拿到新增记录的 id
        noteMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public int updateById(Note note) {
        return noteMapper.updateById(convertToPO(note));
    }

    @Override
    public Optional<Note> findById(Long id) {
        return Optional.ofNullable(convertToDomain(noteMapper.selectById(id)));
    }

    @Override
    public Optional<Note> findByIdAndUserId(Long id, String userId) {
        return Optional.ofNullable(convertToDomain(noteMapper.selectByIdAndUserId(id, userId)));
    }

    @Override
    public List<Note> findByUserIdPaginated(String userId, int limit, int offset) {
        return convertToDomainList(noteMapper.selectByUserIdPaginated(userId, limit, offset));
    }

    @Override
    public List<Note> findTopNotesByUserId(String userId) {
        return convertToDomainList(noteMapper.selectTopNotesByUserId(userId));
    }

    @Override
    public List<Note> findStarNotesByUserId(String userId) {
        return convertToDomainList(noteMapper.selectStarNotesByUserId(userId));
    }

    @Override
    public List<Note> searchByKeyword(String userId, String keyword, int limit) {
        return convertToDomainList(noteMapper.searchByKeyword(userId, keyword, limit));
    }

    @Override
    public int softDelete(Long id, String userId, String operator) {
        return noteMapper.softDelete(id, userId, operator);
    }

    @Override
    public int restore(Long id, String userId, String operator) {
        return noteMapper.restore(id, userId, operator);
    }

    @Override
    public int permanentDelete(Long id, String userId) {
        return noteMapper.permanentDelete(id, userId);
    }

    @Override
    public int incrementViewCount(Long id) {
        // 20261013-A0-2 保持 Mapper 里的 view_count = view_count + 1 数据库侧自增，
        // 不上提为"先查再+1再写"，否则并发访问会丢更新
        return noteMapper.incrementViewCount(id);
    }

    /**
     * PO 转领域模型（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private Note convertToDomain(NotePO po) {
        if (po == null) {
            return null;
        }
        Note domain = new Note();
        domain.setId(po.getId());
        domain.setTitle(po.getTitle());
        domain.setContent(po.getContent());
        domain.setSummary(po.getSummary());
        domain.setNoteType(po.getNoteType());
        domain.setCategory(po.getCategory());
        domain.setProjectId(po.getProjectId());
        domain.setLabelIds(po.getLabelIds());
        domain.setColorTag(po.getColorTag());
        domain.setIsTop(po.getIsTop());
        domain.setIsStar(po.getIsStar());
        domain.setPassword(po.getPassword());
        domain.setVisibility(po.getVisibility());
        domain.setLikeCount(po.getLikeCount());
        domain.setCommentCount(po.getCommentCount());
        domain.setViewCount(po.getViewCount());
        domain.setDelFlag(po.getDelFlag());
        domain.setStatus(po.getStatus());
        domain.setUserId(po.getUserId());
        domain.setCreateBy(po.getCreateBy());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateBy(po.getUpdateBy());
        domain.setUpdateTime(po.getUpdateTime());
        return domain;
    }

    /**
     * 领域模型转 PO（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private NotePO convertToPO(Note domain) {
        if (domain == null) {
            return null;
        }
        NotePO po = new NotePO();
        po.setId(domain.getId());
        po.setTitle(domain.getTitle());
        po.setContent(domain.getContent());
        po.setSummary(domain.getSummary());
        po.setNoteType(domain.getNoteType());
        po.setCategory(domain.getCategory());
        po.setProjectId(domain.getProjectId());
        po.setLabelIds(domain.getLabelIds());
        po.setColorTag(domain.getColorTag());
        po.setIsTop(domain.getIsTop());
        po.setIsStar(domain.getIsStar());
        po.setPassword(domain.getPassword());
        po.setVisibility(domain.getVisibility());
        po.setLikeCount(domain.getLikeCount());
        po.setCommentCount(domain.getCommentCount());
        po.setViewCount(domain.getViewCount());
        po.setDelFlag(domain.getDelFlag());
        po.setStatus(domain.getStatus());
        po.setUserId(domain.getUserId());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        return po;
    }

    private List<Note> convertToDomainList(List<NotePO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }
}
