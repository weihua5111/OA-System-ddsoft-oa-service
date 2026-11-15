package org.flowengine.indicator.infrastructure.persistence.converter;

import org.flowengine.indicator.domain.model.IndCaliber;
import org.flowengine.indicator.infrastructure.persistence.IndCaliberPO;

/**
 * 20261115-chenweihua
 * 口径 PO ↔ 领域模型。布尔 ↔ char(1) '0'/'1'，与仓库其余模块一致。
 */
public final class IndCaliberConverter {

    private static final String TRUE_FLAG = "1";

    private IndCaliberConverter() {
    }

    public static IndCaliber toDomain(IndCaliberPO po) {
        if (po == null) {
            return null;
        }
        IndCaliber c = new IndCaliber();
        c.setName(po.getName());
        c.setDefaultFlag(TRUE_FLAG.equals(po.getIsDefault()));
        c.setEnabled(TRUE_FLAG.equals(po.getEnabled()));
        c.setIngested(TRUE_FLAG.equals(po.getIngested()));
        c.setNote(po.getNote());
        c.setVersion(po.getVersion());
        c.setEffectiveFrom(po.getEffectiveFrom());
        c.setEffectiveTo(po.getEffectiveTo());
        c.setOwner(po.getOwner());
        c.setAdditive(po.getAdditive());
        return c;
    }

    public static IndCaliberPO toPO(String indicatorId, IndCaliber c) {
        if (c == null) {
            return null;
        }
        IndCaliberPO po = new IndCaliberPO();
        po.setIndicatorId(indicatorId);
        po.setName(c.getName());
        po.setIsDefault(c.isDefaultFlag() ? TRUE_FLAG : "0");
        po.setEnabled(c.isEnabled() ? TRUE_FLAG : "0");
        po.setIngested(c.isIngested() ? TRUE_FLAG : "0");
        po.setNote(c.getNote());
        po.setVersion(c.getVersion());
        po.setEffectiveFrom(c.getEffectiveFrom());
        po.setEffectiveTo(c.getEffectiveTo());
        po.setOwner(c.getOwner());
        po.setAdditive(c.getAdditive());
        return po;
    }
}