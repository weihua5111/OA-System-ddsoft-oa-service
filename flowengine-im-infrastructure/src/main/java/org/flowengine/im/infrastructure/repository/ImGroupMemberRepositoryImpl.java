package org.flowengine.im.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.aggregate.ImGroupMember;
import org.flowengine.im.domain.repository.ImGroupMemberRepository;
import org.flowengine.im.infrastructure.mapper.ImGroupMemberMapper;
import org.flowengine.im.infrastructure.persistence.converter.ImGroupMemberConverter;
import org.flowengine.im.infrastructure.persistence.po.ImGroupMemberPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * IM群组成员仓储实现
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ImGroupMemberRepositoryImpl implements ImGroupMemberRepository {

    private final ImGroupMemberMapper memberMapper;

    @Override
    public Optional<ImGroupMember> findById(String id) {
        return Optional.ofNullable(memberMapper.selectById(id));
    }

    @Override
    public List<ImGroupMember> findByGroupId(String groupId) {
        return memberMapper.selectByGroupId(groupId);
    }

    @Override
    public List<String> findMemberIdsByGroupId(String groupId) {
        return memberMapper.selectByGroupId(groupId).stream()
            // 领域侧 userId 已对齐库列 bigint（Long），对外契约仍是字符串 ID，统一出口转换。
            .map(m -> ImGroupMember.toUserIdText(m.getUserId()))
            .toList();
    }

    @Override
    public Optional<ImGroupMember> findByGroupIdAndUserId(String groupId, String userId) {
        Long memberId = parseLong(userId);
        return memberId == null ? Optional.empty() : Optional.ofNullable(memberMapper.selectByGroupIdAndUserId(groupId, memberId));
    }

    @Override
    public List<ImGroupMember> findByUserId(String userId) {
        Long memberId = parseLong(userId);
        return memberId == null ? List.of() : memberMapper.selectByUserId(memberId);
    }

    @Override
    public boolean existsInGroup(String groupId, String userId) {
        Long memberId = parseLong(userId);
        return memberId != null && memberMapper.existsInGroup(groupId, memberId);
    }

    @Override
    public int countByGroupId(String groupId) {
        return memberMapper.countByGroupId(groupId);
    }

    @Override
    public ImGroupMember save(ImGroupMember member) {
        // M4 im I1：MP 主键生成结果回写领域对象（与剥离前实体直挂 Mapper 时同口径）
        ImGroupMemberPO po = ImGroupMemberConverter.toPO(member);
        memberMapper.insert(po);
        member.setId(po.getId());
        return member;
    }

    @Override
    public ImGroupMember update(ImGroupMember member) {
        memberMapper.updateById(ImGroupMemberConverter.toPO(member));
        return member;
    }

    @Override
    public void deleteById(String id) {
        memberMapper.deleteById(id);
    }

    @Override
    public void quitGroup(String groupId, String userId) {
        Long memberId = parseLong(userId);
        if (memberId != null) {
            memberMapper.quitGroup(groupId, memberId);
            log.debug("用户已退出群组: groupId={}, userId={}", groupId, userId);
        }
    }

    @Override
    public void updateMuteStatus(String groupId, String userId, LocalDateTime muteEndTime) {
        Long memberId = parseLong(userId);
        if (memberId != null) {
            memberMapper.updateMuteStatus(groupId, memberId, muteEndTime);
            log.debug("成员禁言状态已更新: groupId={}, userId={}, muteEndTime={}", groupId, userId, muteEndTime);
        }
    }

    private Long parseLong(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
