package org.flowengine.im.infrastructure.persistence.converter;

import org.flowengine.im.domain.model.entity.ImSensitiveWord;
import org.flowengine.im.infrastructure.persistence.po.ImSensitiveWordPO;

/**
 * ImSensitiveWord 领域实体 ↔ 持久化对象转换器（M4 im I1 批：字段差分=0）。
 */
public final class ImSensitiveWordConverter {

    private ImSensitiveWordConverter() {
    }

    public static ImSensitiveWord toDomain(ImSensitiveWordPO po) {
        if (po == null) {
            return null;
        }
        ImSensitiveWord domain = new ImSensitiveWord();
        domain.setId(po.getId());
        domain.setCategory(po.getCategory());
        domain.setWord(po.getWord());
        domain.setIsRegex(po.getIsRegex());
        domain.setStatus(po.getStatus());
        domain.setCreatedBy(po.getCreatedBy());
        domain.setCreatedTime(po.getCreatedTime());
        domain.setUpdatedBy(po.getUpdatedBy());
        domain.setUpdatedTime(po.getUpdatedTime());
        domain.setRemark(po.getRemark());
        return domain;
    }

    public static ImSensitiveWordPO toPO(ImSensitiveWord domain) {
        if (domain == null) {
            return null;
        }
        ImSensitiveWordPO po = new ImSensitiveWordPO();
        po.setId(domain.getId());
        po.setCategory(domain.getCategory());
        po.setWord(domain.getWord());
        po.setIsRegex(domain.getIsRegex());
        po.setStatus(domain.getStatus());
        po.setCreatedBy(domain.getCreatedBy());
        po.setCreatedTime(domain.getCreatedTime());
        po.setUpdatedBy(domain.getUpdatedBy());
        po.setUpdatedTime(domain.getUpdatedTime());
        po.setRemark(domain.getRemark());
        return po;
    }
}
