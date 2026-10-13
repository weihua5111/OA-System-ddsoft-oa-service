package org.flowengine.workflow.application.definition;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.model.definition.FormMacro;
import org.flowengine.workflow.domain.repository.FormMacroRepository;
import org.flowengine.workflow.domain.service.FormMacroComputeService;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 表单宏应用服务
 * CRUD 落库 fe_wf_form_macro；预览/测试走 FormMacroComputeService。
 *
 * 开发时间：2026-09-11
 * 作者：chenweihua
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FormMacroApplicationService {

    private final FormMacroRepository formMacroRepository;
    private final ObjectMapper objectMapper;
    private final FormMacroComputeService formMacroComputeService = new FormMacroComputeService();

    /**
     * 获取宏列表
     */
    public List<Map<String, Object>> getMacroList() {
        List<FormMacro> list = formMacroRepository.findActiveList();
        List<Map<String, Object>> result = new ArrayList<>(list.size());
        for (FormMacro po : list) {
            result.add(toMap(po));
        }
        return result;
    }

    /**
     * 获取宏详情
     */
    public Map<String, Object> getMacro(String id) {
        FormMacro po = formMacroRepository.findByMacroId(id).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("宏不存在: " + id);
        }
        return toMap(po);
    }

    /**
     * 保存宏
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveMacro(Map<String, Object> macro, String userId) {
        if (macro == null || macro.isEmpty()) {
            throw new WorkflowBusinessException("宏数据不能为空");
        }
        String name = asString(macro.get("name"));
        if (name == null || name.isBlank()) {
            throw new WorkflowBusinessException("宏名称不能为空");
        }
        FormMacro po = new FormMacro();
        po.setMacroId("MACRO_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        po.setName(name);
        po.setType(asString(macro.get("type")) != null ? asString(macro.get("type")) : "text");
        po.setFormula(asString(macro.get("formula")));
        po.setConfigJson(toJson(macro.get("config")));
        po.setPreviewHtml(asString(macro.get("previewHtml")));
        po.setStatus(1);
        po.setCreateBy(userId);
        po.setCreateTime(LocalDateTime.now());
        po.setDelFlag(0);
        formMacroRepository.save(po);
        log.info("保存宏成功: macroId={}, userId={}", po.getMacroId(), userId);
    }

    /**
     * 更新宏
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateMacro(String id, Map<String, Object> macro, String userId) {
        FormMacro po = formMacroRepository.findByMacroId(id).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("宏不存在: " + id);
        }
        if (macro == null) {
            throw new WorkflowBusinessException("宏数据不能为空");
        }
        if (macro.containsKey("name")) {
            String name = asString(macro.get("name"));
            if (name == null || name.isBlank()) {
                throw new WorkflowBusinessException("宏名称不能为空");
            }
            po.setName(name);
        }
        if (macro.containsKey("type")) {
            po.setType(asString(macro.get("type")));
        }
        if (macro.containsKey("formula")) {
            po.setFormula(asString(macro.get("formula")));
        }
        if (macro.containsKey("config")) {
            po.setConfigJson(toJson(macro.get("config")));
        }
        if (macro.containsKey("previewHtml")) {
            po.setPreviewHtml(asString(macro.get("previewHtml")));
        }
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        formMacroRepository.updateById(po);
        log.info("更新宏成功: macroId={}, userId={}", id, userId);
    }

    /**
     * 删除宏（软删）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteMacro(String id, String userId) {
        int rows = formMacroRepository.softDeleteByMacroId(id, userId);
        if (rows <= 0) {
            throw new WorkflowBusinessException("宏不存在或已删除: " + id);
        }
        log.info("删除宏成功: macroId={}, userId={}", id, userId);
    }

    /**
     * 预览宏：有公式则计算，否则返回已存预览 HTML
     */
    public Map<String, Object> previewMacro(String id, String data) {
        FormMacro po = formMacroRepository.findByMacroId(id).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("宏不存在: " + id);
        }
        Map<String, Object> result = new HashMap<>(4);
        Map<String, Object> fieldValues = parseData(data);
        if (po.getFormula() != null && !po.getFormula().isBlank()) {
            Object computed = formMacroComputeService.compute(po.getFormula(), fieldValues);
            result.put("value", computed);
            result.put("html", computed != null ? String.valueOf(computed) : "");
        } else {
            result.put("html", po.getPreviewHtml() != null ? po.getPreviewHtml() : "");
        }
        result.put("data", data);
        return result;
    }

    /**
     * 测试宏：对传入公式或已存公式做计算
     */
    public Map<String, Object> testMacro(Map<String, Object> macro) {
        if (macro == null) {
            throw new WorkflowBusinessException("测试数据不能为空");
        }
        String formula = asString(macro.get("formula"));
        if ((formula == null || formula.isBlank()) && macro.get("id") != null) {
            FormMacro po = formMacroRepository.findByMacroId(asString(macro.get("id"))).orElse(null);
            if (po != null) {
                formula = po.getFormula();
            }
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> fieldValues = macro.get("data") instanceof Map
                ? (Map<String, Object>) macro.get("data")
                : Map.of();
        Object computed = formula != null && !formula.isBlank()
                ? formMacroComputeService.compute(formula, fieldValues)
                : null;
        Map<String, Object> result = new HashMap<>(4);
        result.put("success", true);
        result.put("value", computed);
        result.put("html", computed != null ? String.valueOf(computed) : "");
        return result;
    }

    private Map<String, Object> toMap(FormMacro po) {
        Map<String, Object> map = new HashMap<>(10);
        map.put("id", po.getMacroId());
        map.put("name", po.getName());
        map.put("type", po.getType());
        map.put("formula", po.getFormula());
        map.put("config", parseConfig(po.getConfigJson()));
        map.put("previewHtml", po.getPreviewHtml());
        map.put("status", po.getStatus());
        map.put("createTime", po.getCreateTime());
        map.put("updateTime", po.getUpdateTime());
        return map;
    }

    private Map<String, Object> parseConfig(String json) {
        if (json == null || json.isBlank()) {
            return new HashMap<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            log.warn("解析宏配置失败: {}", e.getMessage());
            return new HashMap<>();
        }
    }

    private Map<String, Object> parseData(String data) {
        if (data == null || data.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(data, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }

    private String toJson(Object config) {
        if (config == null) {
            return null;
        }
        if (config instanceof String s) {
            return s;
        }
        try {
            return objectMapper.writeValueAsString(config);
        } catch (Exception e) {
            throw new WorkflowBusinessException("宏配置序列化失败");
        }
    }

    private String asString(Object value) {
        return value == null ? null : value.toString();
    }
}
