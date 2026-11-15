package org.flowengine.indicator.infrastructure.persistence.converter;

import org.flowengine.indicator.domain.model.IndCaliberVersion;
import org.flowengine.indicator.domain.model.IndLineageEdge;
import org.flowengine.indicator.domain.model.IndLineageNode;
import org.flowengine.indicator.domain.model.IndRelation;
import org.flowengine.indicator.domain.model.IndUnitConversion;
import org.flowengine.indicator.infrastructure.persistence.IndCaliberVersionPO;
import org.flowengine.indicator.infrastructure.persistence.IndLineageEdgePO;
import org.flowengine.indicator.infrastructure.persistence.IndLineageNodePO;
import org.flowengine.indicator.infrastructure.persistence.IndRelationPO;
import org.flowengine.indicator.infrastructure.persistence.IndUnitConversionPO;

import java.math.BigDecimal;

/**
 * 20261115-chenweihua
 * 治理类 PO ↔ 领域模型（关系/口径版本/血缘/单位换算）。
 * numeric ↔ double 只在边界转换，算法层全程 double 与前端 IEEE754 对齐。
 */
public final class IndGovernanceConverter {

    private IndGovernanceConverter() {
    }

    public static IndRelation toRelation(IndRelationPO po) {
        if (po == null) {
            return null;
        }
        IndRelation r = new IndRelation();
        r.setId(po.getId());
        r.setType(po.getRelType());
        r.setTargetId(po.getTargetId());
        r.setTargetName(po.getTargetName());
        r.setWeight(po.getWeight() != null ? po.getWeight().doubleValue() : null);
        r.setNote(po.getNote());
        return r;
    }

    public static IndRelationPO toRelationPO(String indicatorId, IndRelation r) {
        if (r == null) {
            return null;
        }
        IndRelationPO po = new IndRelationPO();
        po.setId(r.getId());
        po.setIndicatorId(indicatorId);
        po.setRelType(r.getType());
        po.setTargetId(r.getTargetId());
        po.setTargetName(r.getTargetName());
        po.setWeight(r.getWeight() != null ? BigDecimal.valueOf(r.getWeight()) : null);
        po.setNote(r.getNote());
        return po;
    }

    public static IndCaliberVersion toCaliberVersion(IndCaliberVersionPO po) {
        if (po == null) {
            return null;
        }
        IndCaliberVersion v = new IndCaliberVersion();
        v.setVersion(po.getVersion());
        v.setEffectiveFrom(po.getEffectiveFrom());
        v.setEffectiveTo(po.getEffectiveTo());
        v.setNote(po.getNote());
        v.setOperator(po.getOperator());
        return v;
    }

    /** 口径版本写方向（B4）：版本记录只增不改，changedAt 由仓储落当前时间 */
    public static IndCaliberVersionPO toCaliberVersionPO(String indicatorId, String caliberName, IndCaliberVersion v) {
        if (v == null) {
            return null;
        }
        IndCaliberVersionPO po = new IndCaliberVersionPO();
        po.setIndicatorId(indicatorId);
        po.setCaliberName(caliberName);
        po.setVersion(v.getVersion());
        po.setEffectiveFrom(v.getEffectiveFrom());
        po.setEffectiveTo(v.getEffectiveTo());
        po.setNote(v.getNote());
        po.setOperator(v.getOperator());
        return po;
    }

    public static IndLineageNode toLineageNode(IndLineageNodePO po) {
        if (po == null) {
            return null;
        }
        IndLineageNode n = new IndLineageNode();
        n.setId(po.getId());
        n.setName(po.getName());
        n.setKind(po.getKind());
        n.setLevel(po.getLevel() != null ? po.getLevel() : 0);
        return n;
    }

    public static IndLineageEdge toLineageEdge(IndLineageEdgePO po) {
        if (po == null) {
            return null;
        }
        IndLineageEdge e = new IndLineageEdge();
        e.setFrom(po.getFromId());
        e.setTo(po.getToId());
        e.setRel(po.getRel());
        e.setLabel(po.getLabel());
        return e;
    }

    public static IndUnitConversion toUnitConversion(IndUnitConversionPO po) {
        if (po == null) {
            return null;
        }
        IndUnitConversion u = new IndUnitConversion();
        u.setFrom(po.getFromUnit());
        u.setTo(po.getToUnit());
        u.setFactor(po.getFactor() != null ? po.getFactor().doubleValue() : 1);
        u.setLevels(po.getLevels());
        return u;
    }
}