package org.flowengine.infrastructure.im.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.aggregate.ImAttention;
import org.flowengine.im.domain.model.value.AttentionStatus;
import org.flowengine.im.domain.repository.ImAttentionRepository;
import org.flowengine.infrastructure.im.mapper.ImAttentionMapper;
import org.flowengine.infrastructure.im.po.ImAttentionUserPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * IM 关注仓储（PostgreSQL / MyBatis → im_attention_user）
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ImAttentionRepositoryImpl implements ImAttentionRepository {

    private final ImAttentionMapper mapper;

    @Override
    public ImAttention save(ImAttention attention) {
        ImAttentionUserPO po = toPo(attention);
        Long numericId = parseId(attention.getId());
        if (numericId != null) {
            po.setId(numericId);
        }
        ImAttentionUserPO existing = numericId == null ? null : mapper.selectById(numericId);
        if (existing == null) {
            // 不预置主键：由 MP ASSIGN_ID 生成雪花 Long 并回填 PO，避免毫秒时间戳冒充 bigint 主键
            mapper.insert(po);
            attention.setId(po.getId() == null ? null : String.valueOf(po.getId()));
        } else {
            mapper.updateById(po);
        }
        log.debug("[Attention] 保存关注关系: id={}", attention.getId());
        return attention;
    }

    @Override
    public Optional<ImAttention> findById(String id) {
        Long numericId = parseId(id);
        if (numericId == null) return Optional.empty();
        return Optional.ofNullable(mapper.selectById(numericId)).map(this::toDomain);
    }

    @Override
    public List<ImAttention> findByFromId(String fromId) {
        if (fromId == null) return Collections.emptyList();
        return mapper.selectByFromId(fromId).stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<ImAttention> findByToUserId(String toUserId) {
        if (toUserId == null) return Collections.emptyList();
        return mapper.selectByToUserId(toUserId).stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public Optional<ImAttention> findByFromIdAndToUserId(String fromId, String toUserId) {
        return findByFromId(fromId).stream()
                .filter(a -> toUserId != null && toUserId.equals(a.getToUserId()))
                .findFirst();
    }

    @Override
    public void delete(String id) {
        Long numericId = parseId(id);
        if (numericId != null) {
            mapper.deleteById(numericId);
            log.debug("[Attention] 删除关注关系: id={}", id);
        }
    }

    /** 领域/接口层的字符串 ID 在仓储边界收敛为 bigint，非法 ID 直接判空，不做 ::text 强转绕过索引。 */
    private Long parseId(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public List<String> findMutualAttentionUserIds(String userId) {
        if (userId == null) return Collections.emptyList();
        List<String> ids = mapper.selectMutualAttentionUserIds(userId);
        return ids != null ? ids : Collections.emptyList();
    }

    @Override
    public boolean isAttention(String fromId, String toUserId) {
        if (fromId == null || toUserId == null) return false;
        return mapper.countByAttention(fromId, toUserId) > 0;
    }

    private ImAttention toDomain(ImAttentionUserPO po) {
        ImAttention a = new ImAttention();
        a.setId(po.getId() == null ? null : String.valueOf(po.getId()));
        a.setFromId(po.getFromId());
        a.setToUserId(po.getToUserId());
        a.setStatus(AttentionStatus.fromCodeOrDefault(po.getIsAttention()));
        a.setCreateDate(po.getCreateDate());
        a.setShow(po.getIsShow() == null || po.getIsShow() == 1);
        return a;
    }

    private ImAttentionUserPO toPo(ImAttention attention) {
        ImAttentionUserPO po = new ImAttentionUserPO();
        po.setId(parseId(attention.getId()));
        po.setFromId(attention.getFromId());
        po.setToUserId(attention.getToUserId());
        po.setIsAttention(attention.getStatus() != null ? attention.getStatus().code() : "1");
        po.setCreateDate(attention.getCreateDate() != null ? attention.getCreateDate() : LocalDateTime.now());
        po.setIsShow(attention.isShow() ? 1 : 0);
        return po;
    }
}
