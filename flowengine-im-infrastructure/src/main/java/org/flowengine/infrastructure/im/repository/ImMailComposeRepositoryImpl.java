package org.flowengine.infrastructure.im.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.entity.ImMailCompose;
import org.flowengine.im.domain.repository.ImMailComposeRepository;
import org.flowengine.im.infrastructure.mapper.ImMailComposeMapper;
import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * IM 邮件草稿/发送记录仓储（PostgreSQL / MyBatis）
 */
@Repository
@RequiredArgsConstructor
public class ImMailComposeRepositoryImpl implements ImMailComposeRepository {

    private final ImMailComposeMapper composeMapper;

    @Override
    public Optional<ImMailCompose> findById(String id) {
        Long key = parseId(id);
        if (key == null) return Optional.empty();
        return Optional.ofNullable(composeMapper.selectComposeById(key));
    }

    @Override
    public List<ImMailCompose> findByUserId(Long userId) {
        if (userId == null) return Collections.emptyList();
        return composeMapper.selectBySenderId(userId);
    }

    @Override
    public List<ImMailCompose> findDraftByUserId(Long userId) {
        if (userId == null) return Collections.emptyList();
        return composeMapper.selectBySenderAndStatus(userId, ImMailCompose.STATUS_DRAFT);
    }

    @Override
    public List<ImMailCompose> findSentByUserId(Long userId) {
        if (userId == null) return Collections.emptyList();
        return composeMapper.selectBySenderAndStatus(userId, ImMailCompose.STATUS_SENT);
    }

    @Override
    public ImMailCompose save(ImMailCompose compose) {
        if (compose.getId() == null) {
            composeMapper.insertCompose(compose);
        } else {
            composeMapper.updateCompose(compose);
        }
        return compose;
    }

    @Override
    public void deleteById(String id) {
        Long key = parseId(id);
        if (key != null) {
            composeMapper.softDeleteById(key);
        }
    }

    @Override
    public void deleteByMailId(String mailId) {
        Long key = parseId(mailId);
        if (key != null) {
            composeMapper.softDeleteByMailId(key);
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
