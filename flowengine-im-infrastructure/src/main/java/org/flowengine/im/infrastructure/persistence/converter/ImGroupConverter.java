package org.flowengine.im.infrastructure.persistence.converter;

import org.flowengine.im.domain.model.aggregate.ImGroup;
import org.flowengine.im.domain.model.aggregate.ImGroupMember;
import org.flowengine.im.infrastructure.persistence.po.ImGroupPO;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * ImGroup 领域聚合 ↔ 持久化对象转换器（M4 im I1 批：字段差分=0，含 exist=false 瞬态列）。
 *
 * <p>toDomain 侧 members 走 addAll（聚合根成员集合是 final 字段，语义与 MyBatis resultMap
 * 填充一致：新聚合的空列表接收行数据）；toPO 侧引用透传（瞬态字段不落库，仅供往返等值守卫）。
 */
public final class ImGroupConverter {

    private ImGroupConverter() {
    }

    public static ImGroup toDomain(ImGroupPO po) {
        if (po == null) {
            return null;
        }
        ImGroup domain = new ImGroup();
        domain.setGroupId(po.getGroupId());
        domain.setGroupName(po.getGroupName());
        domain.setGroupAvatar(po.getGroupAvatar());
        domain.setGroupNum(po.getGroupNum());
        domain.setCreateUser(po.getCreateUser());
        domain.setCreateUserName(po.getCreateUserName());
        domain.setCreateUserAvatar(po.getCreateUserAvatar());
        domain.setCreateTime(po.getCreateTime());
        domain.setGroupStatus(po.isGroupStatus());
        domain.setAppListJson(po.getAppListJson());
        domain.setApps(po.getApps());
        domain.setFolderId(po.getFolderId());
        domain.setFolderName(po.getFolderName());
        domain.setAllMuted(po.isAllMuted());
        domain.setStart(po.isStart());
        domain.setTenantId(po.getTenantId());
        domain.setDeleted(po.isDeleted());
        domain.setDelFlag(po.getDelFlag());
        if (po.getMembers() != null) {
            domain.getMembers().addAll(po.getMembers());
        }
        return domain;
    }

    public static ImGroupPO toPO(ImGroup domain) {
        if (domain == null) {
            return null;
        }
        ImGroupPO po = new ImGroupPO();
        po.setGroupId(domain.getGroupId());
        po.setGroupName(domain.getGroupName());
        po.setGroupAvatar(domain.getGroupAvatar());
        po.setGroupNum(domain.getGroupNum());
        po.setCreateUser(domain.getCreateUser());
        po.setCreateUserName(domain.getCreateUserName());
        po.setCreateUserAvatar(domain.getCreateUserAvatar());
        po.setCreateTime(domain.getCreateTime());
        po.setGroupStatus(domain.isGroupStatus());
        po.setAppListJson(domain.getAppListJson());
        po.setApps(domain.getApps());
        po.setFolderId(domain.getFolderId());
        po.setFolderName(domain.getFolderName());
        po.setAllMuted(domain.isAllMuted());
        po.setStart(domain.isStart());
        po.setTenantId(domain.getTenantId());
        po.setDeleted(domain.isDeleted());
        po.setDelFlag(domain.getDelFlag());
        po.setMembers(domain.getMembers());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致，调用方存在原地过滤/排序） */
    public static List<ImGroup> toDomainList(List<ImGroupPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(ImGroupConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
