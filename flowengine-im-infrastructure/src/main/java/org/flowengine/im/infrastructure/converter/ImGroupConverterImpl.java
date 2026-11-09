package org.flowengine.im.infrastructure.converter;

import org.flowengine.im.domain.model.aggregate.ImGroup;
import org.flowengine.im.infrastructure.persistence.po.ImGroupPO;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * ImGroup PO → Domain 转换器实现
 */
@Component
public class ImGroupConverterImpl implements ImGroupConverter {

    @Override
    public ImGroup toDomain(ImGroupPO po) {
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
        // groupStatus 是 String，"1" 表示已解散
        domain.setGroupStatus(!"1".equals(po.getGroupStatus()));
        domain.setAppListJson(po.getAppListJson());
        domain.setApps(po.getApps());
        domain.setFolderId(po.getFolderId());
        domain.setFolderName(po.getFolderName());
        domain.setAllMuted(Boolean.TRUE.equals(po.getAllMuted()));
        domain.setStart("1".equals(po.getStart()));
        domain.setTenantId(po.getTenantId());
        domain.setDelFlag(po.getDelFlag());
        return domain;
    }

    @Override
    public ImGroupPO toPO(ImGroup domain) {
        if (domain == null) {
            return null;
        }
        ImGroupPO po = new ImGroupPO();
        po.setGroupId(domain.getGroupId());
        po.setGroupName(domain.getGroupName());
        po.setGroupAvatar(domain.getGroupAvatar());
        po.setGroupNum(domain.getGroupNum());
        po.setCreateUser(domain.getCreateUser());
        po.setCreateTime(domain.getCreateTime());
        // groupStatus 是 String，"1" 表示已解散
        po.setGroupStatus(domain.isDissolved() ? "1" : "0");
        po.setAppListJson(domain.getAppListJson());
        po.setApps(domain.getApps());
        po.setFolderId(domain.getFolderId());
        po.setFolderName(domain.getFolderName());
        po.setAllMuted(domain.isAllMuted());
        po.setStart(domain.isEnabled() ? "1" : "0");
        po.setTenantId(domain.getTenantId());
        po.setDelFlag(domain.getDelFlag());
        return po;
    }

    @Override
    public List<ImGroup> toDomainList(List<ImGroupPO> poList) {
        return poList == null ? List.of() : poList.stream().map(this::toDomain).toList();
    }

    @Override
    public List<ImGroupPO> toPOList(List<ImGroup> domainList) {
        return domainList == null ? List.of() : domainList.stream().map(this::toPO).toList();
    }
}
