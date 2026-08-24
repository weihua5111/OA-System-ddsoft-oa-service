package org.flowengine.im.infrastructure.converter;

import org.flowengine.im.domain.model.aggregate.ImGroupMember;
import org.flowengine.im.domain.model.value.GroupPosition;
import org.flowengine.im.infrastructure.persistence.po.ImGroupMemberPO;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * ImGroupMember PO → Domain 转换器实现
 */
@Component
public class ImGroupMemberConverterImpl implements ImGroupMemberConverter {

    @Override
    public ImGroupMember toDomain(ImGroupMemberPO po) {
        if (po == null) {
            return null;
        }
        ImGroupMember domain = new ImGroupMember();
        domain.setId(po.getId());
        domain.setGroupId(po.getGroupId());
        domain.setUserId(po.getUserId() == null ? null : String.valueOf(po.getUserId()));
        domain.setUserName(po.getUserName());
        domain.setAvatar(po.getAvatar());
        domain.setNickname(po.getNickname());
        domain.setDeptId(po.getDeptId());
        domain.setDeptName(po.getDeptName());
        domain.setPosition(toPosition(po.getRole()));
        domain.setJoinType(po.getJoinType());
        domain.setJoinTime(po.getJoinTime());
        domain.setLastSpeakTime(po.getLastSpeakTime());
        domain.setSpeakCount(po.getSpeakCount());
        domain.setMuteEndTime(po.getMuteEndTime());
        domain.setIsInGroup(po.getIsInGroup());
        domain.setIsRead(po.getIsRead());
        domain.setLastReadMessageId(po.getLastReadMessageId());
        domain.setUnreadCount(po.getUnreadCount());
        domain.setExtData(po.getExtData());
        domain.setDelFlag(po.getDelFlag());
        return domain;
    }

    @Override
    public ImGroupMemberPO toPO(ImGroupMember domain) {
        if (domain == null) {
            return null;
        }
        ImGroupMemberPO po = new ImGroupMemberPO();
        po.setId(domain.getId());
        po.setGroupId(domain.getGroupId());
        po.setUserId(parseLong(domain.getUserId()));
        po.setUserName(domain.getUserName());
        po.setAvatar(domain.getAvatar());
        po.setNickname(domain.getNickname());
        po.setDeptId(domain.getDeptId());
        po.setDeptName(domain.getDeptName());
        po.setRole(fromPosition(domain.getPosition()));
        po.setJoinType(domain.getJoinType());
        po.setJoinTime(domain.getJoinTime());
        po.setLastSpeakTime(domain.getLastSpeakTime());
        po.setSpeakCount(domain.getSpeakCount());
        po.setMuteEndTime(domain.getMuteEndTime());
        po.setIsInGroup(domain.getIsInGroup());
        po.setIsRead(domain.getIsRead());
        po.setLastReadMessageId(domain.getLastReadMessageId());
        po.setUnreadCount(domain.getUnreadCount());
        po.setExtData(domain.getExtData());
        po.setDelFlag(domain.getDelFlag());
        return po;
    }

    @Override
    public List<ImGroupMember> toDomainList(List<ImGroupMemberPO> poList) {
        return poList == null ? List.of() : poList.stream().map(this::toDomain).toList();
    }

    @Override
    public List<ImGroupMemberPO> toPOList(List<ImGroupMember> domainList) {
        return domainList == null ? List.of() : domainList.stream().map(this::toPO).toList();
    }

    private GroupPosition toPosition(String role) {
        if (role == null) {
            return GroupPosition.MEMBER;
        }
        return switch (role.toLowerCase()) {
            case "owner" -> GroupPosition.OWNER;
            case "admin" -> GroupPosition.ADMIN;
            default -> GroupPosition.MEMBER;
        };
    }

    private String fromPosition(GroupPosition position) {
        if (position == null) {
            return "member";
        }
        return switch (position.code()) {
            case "1" -> "owner";
            case "2" -> "admin";
            default -> "member";
        };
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
