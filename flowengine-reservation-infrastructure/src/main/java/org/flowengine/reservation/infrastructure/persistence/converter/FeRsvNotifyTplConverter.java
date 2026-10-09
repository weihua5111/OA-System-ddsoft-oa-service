package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvNotifyTpl;
import org.flowengine.reservation.infrastructure.persistence.FeRsvNotifyTplPO;

/**
 * 20261009-chenweihua
 * FeRsvNotifyTpl 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvNotifyTplConverter {

    private FeRsvNotifyTplConverter() {
    }

    public static FeRsvNotifyTpl toDomain(FeRsvNotifyTplPO po) {
        if (po == null) {
            return null;
        }
        FeRsvNotifyTpl entity = new FeRsvNotifyTpl();
        entity.setId(po.getId());
        entity.setServiceId(po.getServiceId());
        entity.setEventKey(po.getEventKey());
        entity.setChannel(po.getChannel());
        entity.setTitleTpl(po.getTitleTpl());
        entity.setContentTpl(po.getContentTpl());
        entity.setOffsetMin(po.getOffsetMin());
        entity.setEnabled(po.getEnabled());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvNotifyTplPO toPO(FeRsvNotifyTpl entity) {
        if (entity == null) {
            return null;
        }
        FeRsvNotifyTplPO po = new FeRsvNotifyTplPO();
        po.setId(entity.getId());
        po.setServiceId(entity.getServiceId());
        po.setEventKey(entity.getEventKey());
        po.setChannel(entity.getChannel());
        po.setTitleTpl(entity.getTitleTpl());
        po.setContentTpl(entity.getContentTpl());
        po.setOffsetMin(entity.getOffsetMin());
        po.setEnabled(entity.getEnabled());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
