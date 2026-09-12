package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageFavoriteDTO;
import org.flowengine.application.im.service.ImFavoriteApplicationService;
import org.flowengine.im.domain.model.aggregate.ImMessage;
import org.flowengine.im.domain.repository.GroupRepository;
import org.flowengine.im.domain.repository.ImMessageRepository;
import org.flowengine.im.infrastructure.mapper.ImMessageFavoriteMapper;
import org.flowengine.im.infrastructure.persistence.po.ImMessageFavoritePO;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * P1-6: 消息收藏（DB 持久化 + 参与者校验）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImFavoriteApplicationServiceImpl implements ImFavoriteApplicationService {

    private final ImMessageFavoriteMapper favoriteMapper;
    private final ImMessageRepository messageRepository;
    private final GroupRepository groupRepository;
    private final ImSecurityUtil securityUtil;

    @Override
    @Transactional
    public boolean addFavorite(String msgId) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            log.warn("[Favorite] 添加收藏失败: 用户未登录");
            return false;
        }
        if (msgId == null || msgId.isBlank()) {
            log.warn("[Favorite] 添加收藏失败: 消息ID为空");
            return false;
        }
        String userIdStr = String.valueOf(userId);
        if (favoriteMapper.countByUserIdAndMsgId(userIdStr, msgId) > 0) {
            return true;
        }

        Optional<ImMessage> opt = messageRepository.findById(msgId.trim());
        if (opt.isEmpty()) {
            throw new IllegalArgumentException("消息不存在");
        }
        ImMessage message = opt.get();
        assertCanAccess(userIdStr, message);

        LocalDateTime now = LocalDateTime.now();
        String sessionType = message.getType();
        String peerOrGroup = "group".equals(sessionType)
                ? (message.getToUserId() != null ? message.getToUserId() : message.getSessionId())
                : (userIdStr.equals(message.getFromUserId()) ? message.getToUserId() : message.getFromUserId());
        String sessionName = "group".equals(sessionType)
                ? (message.getToUsername() != null ? message.getToUsername() : "群聊")
                : (userIdStr.equals(message.getFromUserId())
                    ? nz(message.getToUsername(), peerOrGroup)
                    : nz(message.getFromUsername(), peerOrGroup));

        ImMessageFavoritePO po = ImMessageFavoritePO.builder()
                .id(UUID.randomUUID().toString().replace("-", ""))
                .userId(userIdStr)
                .msgId(message.getMsgId())
                .sessionId(message.getSessionId() != null ? message.getSessionId() : peerOrGroup)
                .sessionType(sessionType)
                .sessionName(sessionName)
                .content(message.isWithdrawn() ? "[撤回消息]" : message.getContent())
                .contentType(contentTypeStr(message))
                .senderId(message.getFromUserId())
                .senderName(message.getFromUsername())
                .senderAvatar(message.getFromUserAvatar())
                .favoriteTime(now)
                .createTime(now)
                .build();
        favoriteMapper.insert(po);
        log.info("[Favorite] 添加收藏成功: msgId={}, userId={}", msgId, userId);
        return true;
    }

    @Override
    @Transactional
    public boolean removeFavorite(String id) {
        Long userId = getCurrentUserId();
        if (userId == null || id == null || id.isBlank()) {
            return false;
        }
        int n = favoriteMapper.deleteByIdAndUserId(id.trim(), String.valueOf(userId));
        return n > 0;
    }

    @Override
    @Transactional
    public boolean removeFavoriteByMsgId(String msgId) {
        Long userId = getCurrentUserId();
        if (userId == null || msgId == null || msgId.isBlank()) {
            return false;
        }
        int n = favoriteMapper.deleteByUserIdAndMsgId(String.valueOf(userId), msgId.trim());
        return n > 0;
    }

    @Override
    public List<MessageFavoriteDTO> getFavoriteList(Integer page, Integer pageSize) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            return new ArrayList<>();
        }
        int size = Math.min(Math.max(pageSize == null ? 20 : pageSize, 1), 100);
        int p = Math.max(page == null ? 1 : page, 1);
        int offset = (p - 1) * size;
        List<ImMessageFavoritePO> rows = favoriteMapper.selectByUserId(String.valueOf(userId), size, offset);
        List<MessageFavoriteDTO> list = new ArrayList<>(rows.size());
        for (ImMessageFavoritePO row : rows) {
            list.add(toDto(row));
        }
        return list;
    }

    @Override
    public boolean isFavorited(String msgId) {
        Long userId = getCurrentUserId();
        if (userId == null || msgId == null || msgId.isBlank()) {
            return false;
        }
        return favoriteMapper.countByUserIdAndMsgId(String.valueOf(userId), msgId.trim()) > 0;
    }

    private MessageFavoriteDTO toDto(ImMessageFavoritePO po) {
        MessageFavoriteDTO dto = new MessageFavoriteDTO();
        dto.setId(po.getId());
        dto.setUserId(po.getUserId());
        dto.setMsgId(po.getMsgId());
        dto.setContent(po.getContent());
        dto.setContentType(po.getContentType());
        dto.setSessionId(po.getSessionId());
        dto.setSessionType(po.getSessionType());
        dto.setSessionName(po.getSessionName());
        dto.setSenderId(po.getSenderId());
        dto.setSenderName(po.getSenderName());
        dto.setSenderAvatar(po.getSenderAvatar());
        dto.setCreateTime(po.getFavoriteTime() != null ? po.getFavoriteTime() : po.getCreateTime());
        return dto;
    }

    private void assertCanAccess(String userId, ImMessage message) {
        boolean allowed = userId.equals(message.getFromUserId()) || userId.equals(message.getToUserId());
        // 群消息：toUserId 是群 ID，需校验群成员（chatType=1 或 type=group）
        if (!allowed && ("group".equals(message.getType())
                || (message.getChatType() != null && message.getChatType() == 1))) {
            String groupId = message.getToUserId() != null ? message.getToUserId() : message.getSessionId();
            allowed = groupId != null && groupRepository.isMember(groupId, userId);
        }
        if (!allowed) {
            throw new IllegalArgumentException("无权收藏该消息");
        }
    }

    private String contentTypeStr(ImMessage message) {
        if (message.isWithdrawn()) {
            return "withdraw";
        }
        Integer ct = message.getContentType();
        if (ct == null) return "TEXT";
        return switch (ct) {
            case 1 -> "IMAGE";
            case 2 -> "FILE";
            case 3 -> "VOICE";
            case 4 -> "VIDEO";
            case 5 -> "MERGE_FORWARD";
            case 6 -> "LOCATION";
            default -> "TEXT";
        };
    }

    private static String nz(String value, String fallback) {
        return value != null && !value.isBlank() ? value : fallback;
    }

    private Long getCurrentUserId() {
        try {
            return securityUtil.getCurrentUserId();
        } catch (Exception e) {
            log.trace("[Favorite] 获取当前用户失败: {}", e.getMessage());
            return null;
        }
    }
}
