package org.flowengine.im.infrastructure.persistence.converter;

import org.flowengine.im.domain.model.entity.ImGroupAnnouncement;
import org.flowengine.im.infrastructure.persistence.po.ImGroupAnnouncementPO;

/**
 * ImGroupAnnouncement 领域实体 ↔ 持久化对象转换器（M4 im I1 批：字段差分=0）。
 * deleted 的 false 默认值在两侧类定义中逐字保留，转换器不注入额外兜底。
 */
public final class ImGroupAnnouncementConverter {

    private ImGroupAnnouncementConverter() {
    }

    public static ImGroupAnnouncement toDomain(ImGroupAnnouncementPO po) {
        if (po == null) {
            return null;
        }
        ImGroupAnnouncement domain = new ImGroupAnnouncement();
        domain.setId(po.getId());
        domain.setGroupId(po.getGroupId());
        domain.setContent(po.getContent());
        domain.setPublisherId(po.getPublisherId());
        domain.setPublisherName(po.getPublisherName());
        domain.setPublishTime(po.getPublishTime());
        // 与剥离前 MyBatis 自动映射同口径（callSettersOnNulls=false）：null 列不调 setter，
        // 领域侧 Boolean deleted=false 的字段默认值得以保留
        if (po.getDeleted() != null) {
            domain.setDeleted(po.getDeleted());
        }
        return domain;
    }

    public static ImGroupAnnouncementPO toPO(ImGroupAnnouncement domain) {
        if (domain == null) {
            return null;
        }
        ImGroupAnnouncementPO po = new ImGroupAnnouncementPO();
        po.setId(domain.getId());
        po.setGroupId(domain.getGroupId());
        po.setContent(domain.getContent());
        po.setPublisherId(domain.getPublisherId());
        po.setPublisherName(domain.getPublisherName());
        po.setPublishTime(domain.getPublishTime());
        po.setDeleted(domain.getDeleted());
        return po;
    }
}
