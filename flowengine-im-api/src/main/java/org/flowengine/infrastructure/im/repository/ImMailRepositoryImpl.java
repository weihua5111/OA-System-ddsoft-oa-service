package org.flowengine.infrastructure.im.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.entity.ImMail;
import org.flowengine.im.domain.repository.ImMailRepository;
import org.flowengine.im.infrastructure.mapper.ImMailMapper;
import org.flowengine.im.infrastructure.mapper.ImMailboxMapper;
import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * IM 邮件主表仓储（PostgreSQL / MyBatis）
 */
@Repository
@RequiredArgsConstructor
public class ImMailRepositoryImpl implements ImMailRepository {

    private final ImMailMapper mailMapper;
    private final ImMailboxMapper mailboxMapper;

    @Override
    public Optional<ImMail> findById(String id) {
        Long key = parseId(id);
        if (key == null) return Optional.empty();
        return Optional.ofNullable(mailMapper.selectMailById(key));
    }

    @Override
    public List<ImMail> findByUserId(Long userId) {
        if (userId == null) return Collections.emptyList();
        return mailMapper.selectBySenderId(userId);
    }

    @Override
    public List<ImMail> findByStatus(Long userId, Integer status) {
        if (userId == null) return Collections.emptyList();
        String code = (status != null && status == 1) ? ImMail.STATUS_SENT : ImMail.STATUS_DRAFT;
        return mailMapper.selectBySenderAndStatus(userId, code);
    }

    @Override
    public long countUnread(Long userId) {
        if (userId == null) return 0L;
        return mailboxMapper.countUnread(userId);
    }

    @Override
    public ImMail save(ImMail mail) {
        if (mail.getId() == null) {
            mailMapper.insertMail(mail);
        } else {
            mailMapper.updateMail(mail);
        }
        return mail;
    }

    @Override
    public void deleteById(String id) {
        Long key = parseId(id);
        if (key != null) {
            mailMapper.softDeleteById(key);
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
