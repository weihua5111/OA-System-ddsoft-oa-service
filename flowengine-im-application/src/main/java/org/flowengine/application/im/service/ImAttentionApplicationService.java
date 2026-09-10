package org.flowengine.application.im.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.AttentionDTO;
import org.flowengine.im.domain.model.aggregate.ImAttention;
import org.flowengine.im.domain.repository.ImAttentionRepository;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 20260328-陈伟华-新增：IM关注应用服务
 * <p>
 * 20260911-修复：{@code removeSession} 委托会话服务真实删除，不再空实现。
 */
@Slf4j
@Service
public class ImAttentionApplicationService {

    private final ImAttentionRepository attentionRepository;
    private final ImSessionApplicationService sessionApplicationService;

    public ImAttentionApplicationService(
            ImAttentionRepository attentionRepository,
            @Lazy ImSessionApplicationService sessionApplicationService) {
        this.attentionRepository = attentionRepository;
        this.sessionApplicationService = sessionApplicationService;
    }

    public void addAttention(String toUserId) {
        String fromId = getCurrentUserId();
        if (fromId != null) {
            addAttentionWithId(fromId, toUserId);
        }
    }

    public void deleteAttention(String toUserId) {
        String fromId = getCurrentUserId();
        if (fromId != null) {
            cancelAttention(fromId, toUserId);
        }
    }

    /**
     * 移除与目标用户的会话（好友会话）。
     */
    public void removeSession(String toUserId) {
        if (toUserId == null || toUserId.isBlank()) {
            return;
        }
        sessionApplicationService.removeSession(toUserId, "friend");
        log.info("[Attention] 移除会话: toUserId={}", toUserId);
    }

    @Transactional
    public AttentionDTO addAttentionWithId(String fromId, String toUserId) {
        ImAttention attention = ImAttention.create(
            String.valueOf(System.currentTimeMillis()),
            fromId,
            toUserId
        );
        attentionRepository.save(attention);
        return toDTO(attention);
    }

    @Transactional
    public void cancelAttention(String fromId, String toUserId) {
        attentionRepository.findByFromIdAndToUserId(fromId, toUserId)
            .ifPresent(a -> attentionRepository.delete(a.getId()));
    }

    public List<AttentionDTO> getAttentionList(String userId) {
        List<ImAttention> list = attentionRepository.findByFromId(userId);
        return list.stream().map(this::toDTO).toList();
    }

    public List<String> getAddGroupUserList(String userId) {
        return attentionRepository.findMutualAttentionUserIds(userId);
    }

    public boolean isAttention(String fromId, String toUserId) {
        return attentionRepository.findByFromIdAndToUserId(fromId, toUserId).isPresent();
    }

    private String getCurrentUserId() {
        try {
            Object result = Class.forName("org.flowengine.common.satoken.utils.LoginHelper")
                .getMethod("getUserId")
                .invoke(null);
            return result != null ? String.valueOf(result) : null;
        } catch (Exception e) {
            return null;
        }
    }

    private AttentionDTO toDTO(ImAttention attention) {
        if (attention == null) {
            return null;
        }
        AttentionDTO dto = new AttentionDTO();
        dto.setId(attention.getId());
        dto.setFromId(attention.getFromId());
        dto.setToUserId(attention.getToUserId());
        dto.setStatus(attention.getCode());
        dto.setCreateDate(attention.getCreateDate());
        dto.setShow(attention.isShow());
        return dto;
    }
}
