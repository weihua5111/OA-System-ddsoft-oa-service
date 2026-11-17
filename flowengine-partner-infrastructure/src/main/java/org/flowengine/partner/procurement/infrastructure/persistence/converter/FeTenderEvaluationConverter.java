package org.flowengine.partner.procurement.infrastructure.persistence.converter;

import org.flowengine.partner.infrastructure.persistence.converter.TenderConverterSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderEvaluation;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderEvaluationPO;

/**
 * 评标记录实体 ↔ PO 转换器（06 卷，手写）。20261117-chenweihua：weights Map ↔ 四 numeric 列；committee/scores/deviations JSON 透传。
 */
public final class FeTenderEvaluationConverter {

    private FeTenderEvaluationConverter() {
    }

    public static FeTenderEvaluation toDomain(FeTenderEvaluationPO po) {
        if (po == null) {
            return null;
        }
        FeTenderEvaluation e = new FeTenderEvaluation();
        e.setId(po.getId());
        e.setProjectId(po.getProjectId());
        e.setLotId(po.getLotId());
        e.setMethod(po.getMethod());
        e.setWeights(TenderConverterSupport.weightsToMap(po.getWeightPrice(), po.getWeightTech(),
                po.getWeightCommercial(), po.getWeightDelivery()));
        e.setCommittee(po.getCommittee());
        e.setScores(po.getScores());
        e.setDeviations(po.getDeviations());
        e.setReport(po.getReport());
        e.setStatus(po.getStatus());
        e.setDrawBatch(po.getDrawBatch());
        e.setDrawSeed(po.getDrawSeed());
        e.setRemark(po.getRemark());
        e.setDelFlag(po.getDelFlag());
        e.setTenantId(po.getTenantId());
        e.setCreateBy(po.getCreateBy());
        e.setCreateTime(po.getCreateTime());
        e.setUpdateBy(po.getUpdateBy());
        e.setUpdateTime(po.getUpdateTime());
        return e;
    }

    public static FeTenderEvaluationPO toPO(FeTenderEvaluation e) {
        if (e == null) {
            return null;
        }
        FeTenderEvaluationPO po = new FeTenderEvaluationPO();
        po.setId(e.getId());
        po.setProjectId(e.getProjectId());
        po.setLotId(e.getLotId());
        po.setMethod(e.getMethod());
        po.setWeightPrice(TenderConverterSupport.weightOf(e.getWeights(), "price"));
        po.setWeightTech(TenderConverterSupport.weightOf(e.getWeights(), "tech"));
        po.setWeightCommercial(TenderConverterSupport.weightOf(e.getWeights(), "commercial"));
        po.setWeightDelivery(TenderConverterSupport.weightOf(e.getWeights(), "delivery"));
        po.setCommittee(e.getCommittee());
        po.setScores(e.getScores());
        po.setDeviations(e.getDeviations());
        po.setReport(e.getReport());
        po.setStatus(e.getStatus());
        po.setDrawBatch(e.getDrawBatch());
        po.setDrawSeed(e.getDrawSeed());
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