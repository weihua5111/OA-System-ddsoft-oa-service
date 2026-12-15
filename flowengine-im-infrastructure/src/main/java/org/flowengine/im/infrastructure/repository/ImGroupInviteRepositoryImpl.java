package org.flowengine.im.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.aggregate.ImGroupInvite;
import org.flowengine.im.domain.repository.ImGroupInviteRepository;
import org.flowengine.im.infrastructure.mapper.ImGroupInviteMapper;
import org.flowengine.im.infrastructure.persistence.converter.ImGroupInviteConverter;
import org.flowengine.im.infrastructure.persistence.po.ImGroupInvitePO;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * IM 群邀请链接仓储实现
 *
 * 20261206-chenweihua
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ImGroupInviteRepositoryImpl implements ImGroupInviteRepository {

    private final ImGroupInviteMapper inviteMapper;

    @Override
    public Optional<ImGroupInvite> findByToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(inviteMapper.selectByToken(token.trim()));
    }

    @Override
    public Optional<ImGroupInvite> findActiveByGroupId(String groupId) {
        if (groupId == null || groupId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(inviteMapper.selectActiveByGroupId(groupId));
    }

    @Override
    public ImGroupInvite save(ImGroupInvite invite) {
        // M4 im I1：MP 主键生成结果回写领域对象（与剥离前实体直挂 Mapper 时同口径）
        ImGroupInvitePO po = ImGroupInviteConverter.toPO(invite);
        inviteMapper.insert(po);
        invite.setId(po.getId());
        return invite;
    }

    @Override
    public int increaseUsedCount(String id) {
        return id == null ? 0 : inviteMapper.increaseUsedCount(id);
    }
}
