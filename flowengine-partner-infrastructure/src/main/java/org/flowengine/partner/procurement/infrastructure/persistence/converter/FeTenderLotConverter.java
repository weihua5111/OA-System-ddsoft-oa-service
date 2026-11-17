package org.flowengine.partner.procurement.infrastructure.persistence.converter;

import org.flowengine.partner.infrastructure.persistence.converter.TenderConverterSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderLotPO;

/**
 * 标段实体 ↔ PO 转换器（06 卷，手写）。20261117-chenweihua：weights Map ↔ 四 numeric 列；截止带小时边界转换。
 */
public final class FeTenderLotConverter {

    private FeTenderLotConverter() {
    }

    public static FeTenderLot toDomain(FeTenderLotPO po) {
        if (po == null) {
            return null;
        }
        FeTenderLot e = new FeTenderLot();
        e.setId(po.getId());
        e.setProjectId(po.getProjectId());
        e.setLotNo(po.getLotNo());
        e.setTitle(po.getTitle());
        e.setItemCount(po.getItemCount());
        e.setBudget(po.getBudget());
        e.setCap(po.getCap());
        e.setEvalMethod(po.getEvalMethod());
        e.setWeights(TenderConverterSupport.weightsToMap(po.getWeightPrice(), po.getWeightTech(),
                po.getWeightCommercial(), po.getWeightDelivery()));
        e.setRegisterDeadline(TenderConverterSupport.formatDateTime(po.getRegisterDeadline()));
        e.setBidDeadline(TenderConverterSupport.formatDateTime(po.getBidDeadline()));
        e.setStatus(po.getStatus());
        e.setWinnerId(po.getWinnerId());
        e.setAwardAmount(po.getAwardAmount());
        e.setRemark(po.getRemark());
        e.setDelFlag(po.getDelFlag());
        e.setTenantId(po.getTenantId());
        e.setCreateBy(po.getCreateBy());
        e.setCreateTime(po.getCreateTime());
        e.setUpdateBy(po.getUpdateBy());
        e.setUpdateTime(po.getUpdateTime());
        return e;
    }

    public static FeTenderLotPO toPO(FeTenderLot e) {
        if (e == null) {
            return null;
        }
        FeTenderLotPO po = new FeTenderLotPO();
        po.setId(e.getId());
        po.setProjectId(e.getProjectId());
        po.setLotNo(e.getLotNo());
        po.setTitle(e.getTitle());
        po.setItemCount(e.getItemCount());
        po.setBudget(e.getBudget());
        po.setCap(e.getCap());
        po.setEvalMethod(e.getEvalMethod());
        po.setWeightPrice(TenderConverterSupport.weightOf(e.getWeights(), "price"));
        po.setWeightTech(TenderConverterSupport.weightOf(e.getWeights(), "tech"));
        po.setWeightCommercial(TenderConverterSupport.weightOf(e.getWeights(), "commercial"));
        po.setWeightDelivery(TenderConverterSupport.weightOf(e.getWeights(), "delivery"));
        po.setRegisterDeadline(TenderConverterSupport.parseDateTime(e.getRegisterDeadline(), "报名截止"));
        po.setBidDeadline(TenderConverterSupport.parseDateTime(e.getBidDeadline(), "投标截止"));
        po.setStatus(e.getStatus());
        po.setWinnerId(e.getWinnerId());
        po.setAwardAmount(e.getAwardAmount());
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