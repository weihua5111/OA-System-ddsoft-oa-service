package org.flowengine.infrastructure.im.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.aggregate.ImSysMessage;
import org.flowengine.im.domain.repository.ImSysMessageRepository;
import org.flowengine.infrastructure.im.mapper.ImSysMsgContentMapper;
import org.flowengine.infrastructure.im.po.ImSysMsgContentPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * IM 系统消息仓储（PostgreSQL / MyBatis → im_sys_msg_content）
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ImSysMessageRepositoryImpl implements ImSysMessageRepository {

    private final ImSysMsgContentMapper mapper;

    @Override
    public ImSysMessage save(ImSysMessage sysMessage) {
        ImSysMsgContentPO po = toPo(sysMessage);
        if (po.getMsgId() == null || po.getMsgId().isBlank()) {
            po.setMsgId(UUID.randomUUID().toString().replace("-", ""));
            sysMessage.setMsgId(po.getMsgId());
        }
        ImSysMsgContentPO existing = mapper.selectById(po.getMsgId());
        if (existing == null) {
            mapper.insert(po);
        } else {
            mapper.updateById(po);
        }
        log.debug("[SysMessage] 保存系统消息: msgId={}", sysMessage.getMsgId());
        return sysMessage;
    }

    @Override
    public Optional<ImSysMessage> findById(String msgId) {
        if (msgId == null || msgId.isBlank()) return Optional.empty();
        return Optional.ofNullable(mapper.selectById(msgId)).map(this::toDomain);
    }

    @Override
    public List<ImSysMessage> findByToUserId(String toUserId) {
        if (toUserId == null) return Collections.emptyList();
        return mapper.selectByToUserId(toUserId).stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public long countUnreadByToUserId(String toUserId) {
        if (toUserId == null) return 0L;
        return mapper.countUnreadByToUserId(toUserId);
    }

    @Override
    public void markAsRead(String msgId) {
        if (msgId != null && !msgId.isBlank()) {
            mapper.markAsRead(msgId);
            log.debug("[SysMessage] 标记消息已读: msgId={}", msgId);
        }
    }

    @Override
    public void markAllAsRead(String toUserId) {
        if (toUserId != null) {
            mapper.markAllAsRead(toUserId);
            log.debug("[SysMessage] 标记所有消息已读: toUserId={}", toUserId);
        }
    }

    @Override
    public void delete(String msgId) {
        if (msgId != null && !msgId.isBlank()) {
            mapper.deleteById(msgId);
            log.debug("[SysMessage] 删除消息: msgId={}", msgId);
        }
    }

    private ImSysMessage toDomain(ImSysMsgContentPO po) {
        ImSysMessage msg = new ImSysMessage();
        msg.setMsgId(po.getMsgId());
        msg.setUserId(po.getUserId());
        msg.setToUserId(po.getToUserId());
        msg.setTitleId(po.getTitleId());
        msg.setTitle(po.getTitle());
        msg.setContent(po.getContent());
        msg.setContentUrl(po.getContentUrl());
        msg.setContentType(po.getContentType());
        msg.setTimestamp(po.getTimestamp());
        // DB: read_state 0=未读 1=已读（历史默认 1，查询未读按 0）
        msg.setRead(po.getReadState() != null && po.getReadState() != 0);
        msg.setReceived(po.getMsgReceiveType() != null && po.getMsgReceiveType() == 1);
        msg.setLogId(po.getLogId());
        return msg;
    }

    private ImSysMsgContentPO toPo(ImSysMessage msg) {
        ImSysMsgContentPO po = new ImSysMsgContentPO();
        po.setMsgId(msg.getMsgId());
        po.setUserId(msg.getUserId());
        po.setToUserId(msg.getToUserId());
        po.setTitleId(msg.getTitleId());
        po.setTitle(msg.getTitle());
        po.setContent(msg.getContent());
        po.setContentUrl(msg.getContentUrl());
        po.setContentType(msg.getContentType() != null ? msg.getContentType() : "TEXT");
        po.setTimestamp(msg.getTimestamp() != null ? msg.getTimestamp() : LocalDateTime.now());
        po.setReadState(msg.isRead() ? 1 : 0);
        po.setMsgReceiveType(msg.isReceived() ? 1 : 0);
        po.setLogId(msg.getLogId());
        return po;
    }
}
