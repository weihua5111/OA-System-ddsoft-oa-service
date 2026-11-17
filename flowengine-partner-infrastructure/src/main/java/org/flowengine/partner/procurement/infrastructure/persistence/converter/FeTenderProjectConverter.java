package org.flowengine.partner.procurement.infrastructure.persistence.converter;

import org.flowengine.partner.infrastructure.persistence.converter.TenderConverterSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderProjectPO;

/**
 * 招标项目实体 ↔ PO 转换器（06 卷，手写）。20261117-chenweihua：createdAt 日期粒度边界转换；JSON 数组原样透传。
 */
public final class FeTenderProjectConverter {

    private FeTenderProjectConverter() {
    }

    public static FeTenderProject toDomain(FeTenderProjectPO po) {
        if (po == null) {
            return null;
        }
        FeTenderProject e = new FeTenderProject();
        e.setId(po.getId());
        e.setCode(po.getCode());
        e.setName(po.getName());
        e.setCategory(po.getCategory());
        e.setMethod(po.getMethod());
        e.setBudget(po.getBudget());
        e.setEstimate(po.getEstimate());
        e.setCap(po.getCap());
        e.setStatus(po.getStatus());
        e.setOrgId(po.getOrgId());
        e.setOrgName(po.getOrgName());
        e.setPlanYear(po.getPlanYear());
        e.setOwner(po.getOwner());
        e.setCreatedAt(TenderConverterSupport.formatDate(po.getCreatedAt()));
        e.setDescription(po.getDescription());
        e.setMilestones(po.getMilestones());
        e.setLotIds(po.getLotIds());
        e.setRemark(po.getRemark());
        e.setDelFlag(po.getDelFlag());
        e.setTenantId(po.getTenantId());
        e.setCreateBy(po.getCreateBy());
        e.setCreateTime(po.getCreateTime());
        e.setUpdateBy(po.getUpdateBy());
        e.setUpdateTime(po.getUpdateTime());
        return e;
    }

    public static FeTenderProjectPO toPO(FeTenderProject e) {
        if (e == null) {
            return null;
        }
        FeTenderProjectPO po = new FeTenderProjectPO();
        po.setId(e.getId());
        po.setCode(e.getCode());
        po.setName(e.getName());
        po.setCategory(e.getCategory());
        po.setMethod(e.getMethod());
        po.setBudget(e.getBudget());
        po.setEstimate(e.getEstimate());
        po.setCap(e.getCap());
        po.setStatus(e.getStatus());
        po.setOrgId(e.getOrgId());
        po.setOrgName(e.getOrgName());
        po.setPlanYear(e.getPlanYear());
        po.setOwner(e.getOwner());
        po.setCreatedAt(TenderConverterSupport.parseDate(e.getCreatedAt(), "立项日期"));
        po.setDescription(e.getDescription());
        po.setMilestones(e.getMilestones());
        po.setLotIds(e.getLotIds());
        po.setRemark(e.getRemark());
        po.setDelFlag(e.getDelFlag());
        po.setTenantId(e.getTenantId());
        po.setCreateBy(e.getCreateBy());
        po.setCreateTime(e.getCreateTime());
        po.setUpdateBy(e.getUpdateBy());
        po.setUpdateTime(e.getUpdateTime());
        return po;
    }
}