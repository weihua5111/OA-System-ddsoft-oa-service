package org.flowengine.indicator.infrastructure.persistence.converter;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.indicator.domain.model.IndIndicator;
import org.flowengine.indicator.domain.model.IndSemantic;
import org.flowengine.indicator.domain.model.IndTech;
import org.flowengine.indicator.infrastructure.persistence.IndIndicatorPO;

import java.math.BigDecimal;
import java.util.List;

/**
 * 20261115-chenweihua
 * 指标字典 PO ↔ 领域模型。SQL 敏感词换名列在此映射回契约字段：
 * precisionVal→precision、indLevel→level。boards/tech/semantics 三个 JSON 文本字段
 * 用共享 ObjectMapper 解析（线程安全）；calibers/relations 不在主表，由应用层另行装配。
 */
public final class IndIndicatorConverter {

    private static final ObjectMapper JSON = new ObjectMapper()
        .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
        .setSerializationInclusion(JsonInclude.Include.NON_NULL);

    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<List<String>>() {
    };

    private IndIndicatorConverter() {
    }

    public static IndIndicator toDomain(IndIndicatorPO po) {
        if (po == null) {
            return null;
        }
        IndIndicator ind = new IndIndicator();
        ind.setId(po.getId());
        ind.setCode(po.getCode());
        ind.setName(po.getName());
        ind.setDomain(po.getDomain());
        ind.setUnit(po.getUnit());
        ind.setKind(po.getKind());
        ind.setDir(po.getDir() != null ? po.getDir() : 1);
        ind.setDept(po.getDept());
        ind.setBase(po.getBase() != null ? po.getBase().doubleValue() : 0);
        ind.setTarget(po.getTarget() != null ? po.getTarget().doubleValue() : 0);
        ind.setSource(po.getSource());
        ind.setCycle(po.getCycle());
        ind.setDefinition(po.getDefinition());
        ind.setFormula(po.getFormula());
        ind.setPrecision(po.getPrecisionVal() != null ? po.getPrecisionVal() : 2);
        ind.setBoards(readJson(po.getBoardsJson(), STRING_LIST));
        ind.setLevels(po.getLevels());
        ind.setFirstOut(po.getFirstOut());
        ind.setStatus(po.getStatus());
        ind.setMonitorStatus(po.getMonitorStatus());
        ind.setIngestStatus(po.getIngestStatus());
        ind.setOwnerBiz(po.getOwnerBiz());
        ind.setOwnerData(po.getOwnerData());
        ind.setLevel(po.getIndLevel());
        ind.setDataUpdatedAt(po.getDataUpdatedAt());
        ind.setTech(readJson(po.getTechJson(), IndTech.class));
        ind.setSemantics(readJson(po.getSemanticsJson(), IndSemantic.class));
        return ind;
    }

    public static IndIndicatorPO toPO(IndIndicator ind) {
        if (ind == null) {
            return null;
        }
        IndIndicatorPO po = new IndIndicatorPO();
        po.setId(ind.getId());
        po.setCode(ind.getCode());
        po.setName(ind.getName());
        po.setDomain(ind.getDomain());
        po.setUnit(ind.getUnit());
        po.setKind(ind.getKind());
        po.setDir(ind.getDir());
        po.setDept(ind.getDept());
        po.setBase(BigDecimal.valueOf(ind.getBase()));
        po.setTarget(BigDecimal.valueOf(ind.getTarget()));
        po.setSource(ind.getSource());
        po.setCycle(ind.getCycle());
        po.setDefinition(ind.getDefinition());
        po.setFormula(ind.getFormula());
        po.setPrecisionVal(ind.getPrecision());
        po.setBoardsJson(writeJson(ind.getBoards()));
        po.setLevels(ind.getLevels());
        po.setFirstOut(ind.getFirstOut());
        po.setStatus(ind.getStatus());
        po.setMonitorStatus(ind.getMonitorStatus());
        po.setIngestStatus(ind.getIngestStatus());
        po.setOwnerBiz(ind.getOwnerBiz());
        po.setOwnerData(ind.getOwnerData());
        po.setIndLevel(ind.getLevel());
        po.setDataUpdatedAt(ind.getDataUpdatedAt());
        po.setTechJson(writeJson(ind.getTech()));
        po.setSemanticsJson(writeJson(ind.getSemantics()));
        return po;
    }

    private static <T> T readJson(String json, Class<T> type) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return JSON.readValue(json, type);
        } catch (Exception e) {
            // 库内 JSON 由本模块写入，解析失败说明数据被外部改坏，必须显性暴露而不是静默吞掉
            throw new IllegalStateException("指标 JSON 字段解析失败：" + type.getSimpleName(), e);
        }
    }

    private static <T> T readJson(String json, TypeReference<T> type) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return JSON.readValue(json, type);
        } catch (Exception e) {
            throw new IllegalStateException("指标 JSON 字段解析失败", e);
        }
    }

    private static String writeJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return JSON.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("指标 JSON 字段序列化失败", e);
        }
    }
}