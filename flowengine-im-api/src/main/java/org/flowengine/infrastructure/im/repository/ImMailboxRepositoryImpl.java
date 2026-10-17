package org.flowengine.infrastructure.im.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.entity.ImMailbox;
import org.flowengine.im.domain.repository.ImMailboxRepository;
import org.flowengine.im.infrastructure.mapper.ImMailboxMapper;
import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * IM 收件箱仓储（PostgreSQL / MyBatis）
 */
@Repository
@RequiredArgsConstructor
public class ImMailboxRepositoryImpl implements ImMailboxRepository {

    private final ImMailboxMapper mailboxMapper;

    @Override
    public Optional<ImMailbox> findById(String id) {
        Long key = parseId(id);
        if (key == null) return Optional.empty();
        return Optional.ofNullable(mailboxMapper.selectMailboxById(key));
    }

    @Override
    public List<ImMailbox> findByMailId(String mailId) {
        Long key = parseId(mailId);
        if (key == null) return Collections.emptyList();
        return mailboxMapper.selectByMailId(key);
    }

    @Override
    public boolean isReceiver(String mailId, Long receiverId) {
        // 20261017-chenweihua：授权判据不能跟着软删标记走 ——
        // 用户删自己的收件箱副本、或发件人删邮件连带软删全体收件箱行，
        // 都不该让收件人永久失去阅读这封邮件的权利。
        Long key = parseId(mailId);
        if (key == null || receiverId == null) return false;
        return mailboxMapper.countReceiverRegardlessOfDeleted(key, receiverId) > 0;
    }

    @Override
    public List<ImMailbox> findByUserId(Long userId) {
        if (userId == null) return Collections.emptyList();
        return mailboxMapper.selectByReceiverId(userId);
    }

    @Override
    public List<ImMailbox> findByUserIdAndStatus(Long userId, Integer status) {
        if (userId == null) return Collections.emptyList();
        String read = (status != null && status == 1) ? ImMailbox.READ_YES : ImMailbox.READ_NO;
        return mailboxMapper.selectByReceiverAndRead(userId, read);
    }

    @Override
    public ImMailbox save(ImMailbox mailbox) {
        if (mailbox.getId() == null) {
            mailboxMapper.insertMailbox(mailbox);
        } else {
            mailboxMapper.updateMailbox(mailbox);
        }
        return mailbox;
    }

    @Override
    public void deleteById(String id) {
        Long key = parseId(id);
        if (key != null) {
            mailboxMapper.softDeleteById(key);
        }
    }

    @Override
    public void deleteByMailId(String mailId) {
        Long key = parseId(mailId);
        if (key != null) {
            mailboxMapper.softDeleteByMailId(key);
        }
    }

    private static Long parseId(String id) {
        if (id == null || id.isBlank()) return null;
        try {
            return Long.parseLong(id.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
