package org.flowengine.im.infrastructure.persistence.converter;

import org.flowengine.im.domain.model.aggregate.ImGroupMember;
import org.flowengine.im.infrastructure.persistence.po.ImGroupMemberPO;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * ImGroupMember 领域实体 ↔ 持久化对象转换器（M4 im I1 批：字段差分=0）。
 *
 * <p>role 的读写口径与剥离前逐字一致：MP/XML resultMap 当年经 {@code setRole} 归一化
 * （owner/admin/member，脏值落 member），本类 toDomain 同样走 setter；
 * toPO 走 {@code getRole()}（null 兜底 member），与 MP insert/update 读 getter 的
 * 属性取值口径同源。
 */
public final class ImGroupMemberConverter {

    private ImGroupMemberConverter() {
    }

    public static ImGroupMember toDomain(ImGroupMemberPO po) {
        if (po == null) {
            return null;
        }
        ImGroupMember domain = new ImGroupMember();
        domain.setId(po.getId());
        domain.setGroupId(po.getGroupId());
        domain.setUserId(po.getUserId());
        domain.setUserName(po.getUserName());
        domain.setAvatar(po.getAvatar());
        domain.setNickname(po.getNickname());
        domain.setDeptId(po.getDeptId());
        domain.setDeptName(po.getDeptName());
        domain.setRole(po.getRole());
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
        domain.setCreateTime(po.getCreateTime());
        domain.setTenantId(po.getTenantId());
        return domain;
    }

    public static ImGroupMemberPO toPO(ImGroupMember domain) {
        if (domain == null) {
            return null;
        }
        ImGroupMemberPO po = new ImGroupMemberPO();
        po.setId(domain.getId());
        po.setGroupId(domain.getGroupId());
        po.setUserId(domain.getUserId());
        po.setUserName(domain.getUserName());
        po.setAvatar(domain.getAvatar());
        po.setNickname(domain.getNickname());
        po.setDeptId(domain.getDeptId());
        po.setDeptName(domain.getDeptName());
        po.setRole(domain.getRole());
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
        po.setCreateTime(domain.getCreateTime());
        po.setTenantId(domain.getTenantId());
        return po;
    }

    public static List<ImGroupMember> toDomainList(List<ImGroupMemberPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(ImGroupMemberConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
