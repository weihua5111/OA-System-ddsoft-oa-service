package org.flowengine.application.im.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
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

    /**
     * 深分页上限：最多翻到第 10 万条。
     * <p>
     * 20261017-chenweihua：OFFSET 是要数据库先扫过再丢弃的，超过这个量级没有性能意义，
     * 不设限等于允许构造 page 参数把数据库拖垮。上限值取业务上不可能触及的量级，
     * 正常用户永远碰不到，只拦恶意构造。
     */
    private static final long MAX_PAGE_OFFSET = 100_000L;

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
    public IPage<MessageFavoriteDTO> getFavoriteList(Integer page, Integer pageSize) {
        int size = Math.min(Math.max(pageSize == null ? 20 : pageSize, 1), 100);
        int p = Math.max(page == null ? 1 : page, 1);
        Long userId = getCurrentUserId();
        if (userId == null) {
            return new Page<>(p, size);
        }
        // 20261017-chenweihua：offset 改 long。
        // 原来 (p - 1) * size 用 int，page=21500000、pageSize=100 时结果回绕成负数，
        // PostgreSQL 直接拒绝（OFFSET 不能为负），错误又被 Controller 的 catch(Exception)
        // 吞成"获取收藏列表失败"，本该是参数校验的问题被表现成数据库故障。
        // 顺带加了深分页上限：offset 再大也是全表扫完再丢弃，深翻页没有性能意义，
        // 不设限等于允许构造参数把数据库拖垮。
        long offset = Math.min((long) (p - 1) * size, MAX_PAGE_OFFSET);
        List<ImMessageFavoritePO> rows = favoriteMapper.selectByUserId(String.valueOf(userId), size, offset);
        List<MessageFavoriteDTO> list = new ArrayList<>(rows.size());
        for (ImMessageFavoritePO row : rows) {
            list.add(toDto(row));
        }
        // 20261017-chenweihua：这里是手写 LIMIT/OFFSET 查询，不是 MP 的 selectPage，
        // total 不会被自动回填，必须显式 count 一次，否则前端分页控件拿不到总条数。
        // 代价是每次请求多一条 COUNT，走 user_id 索引（idx_im_fav_user_time），收藏量级下可忽略。
        Page<MessageFavoriteDTO> result = new Page<>(p, size);
        result.setRecords(list);
        result.setTotal(favoriteMapper.countByUserId(String.valueOf(userId)));
        return result;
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
