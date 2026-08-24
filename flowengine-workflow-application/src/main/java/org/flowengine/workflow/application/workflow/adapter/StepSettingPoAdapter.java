package org.flowengine.workflow.application.workflow.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSettingPO;

/**
 * 步骤配置适配器 —— PR #5 复盘修复版。
 * <p>v3 路径已废弃（PO + Mapper + Repository 全部删除），本类只保留 legacy PO 适配。
 *
 * @author weihua
 * @since 2026-08-05
 */
public class StepSettingPoAdapter {

    private final String stepId;
    private final JsonNode doc;

    public StepSettingPoAdapter(String stepId, JsonNode doc) {
        this.stepId = stepId;
        this.doc = doc;
    }

    /**
     * 把 legacy {@link StepSettingPO} 转为 adapter（doc 字段映射为 JsonNode 子集）。
     * <p>仅透出"布局 / 可见性 / 意见框 / 表单 / 按钮 / 用户"等 Profile 关心的字段；
     * 14 Tab 中其余列本类不关心。
     */
    public StepSettingPoAdapter(StepSettingPO po, com.fasterxml.jackson.databind.ObjectMapper mapper) {
        this.stepId = po != null ? po.getStepId() : null;
        this.doc = po == null ? null : legacyPoToDoc(po, mapper);
    }

    private static JsonNode legacyPoToDoc(StepSettingPO po, com.fasterxml.jackson.databind.ObjectMapper mapper) {
        if (po == null) return null;
        ObjectNode node = mapper.createObjectNode();
        putIfPresent(node, "pcStepPosition", po.getPcStepPosition());
        putIfPresent(node, "pcStepStyle", po.getPcStepStyle());
        putIfPresent(node, "showProcessStepChart", po.getShowProcessStepChart());
        putIfPresent(node, "showPublicAtt", po.getShowPublicAtt());
        putIfPresent(node, "showRelatedData", po.getShowRelatedData());
        putIfPresent(node, "showOpinionEdit", po.getShowOpinionEdit());
        putIfPresent(node, "showCustomLabel", po.getShowCustomLabel());
        putIfPresent(node, "showAutographPhoto", po.getShowAutographPhoto());
        putIfPresent(node, "showQuick", po.getShowQuick());
        putIfPresent(node, "showAgree", po.getShowAgree());
        putIfPresent(node, "requiredOption", po.getRequiredOption());
        putIfPresent(node, "agreeRequired", po.getAgreeRequired());
        putIfPresent(node, "disagreeRequired", po.getDisagreeRequired());
        putIfPresent(node, "requiredOpinion", po.getRequiredOpinion());
        putIfPresent(node, "opinionStyle", po.getOpinionStyle());
        putIfPresent(node, "opinionName", po.getOpinionName());
        putIfPresent(node, "opinionTip", po.getOpinionTip());
        putIfPresent(node, "backupOpinionAbled", po.getBackupOpinionAbled());
        if (po.getFormConfig() != null && !po.getFormConfig().isBlank()) {
            node.put("formConfig", po.getFormConfig());
        }
        if (po.getButtonConfig() != null && !po.getButtonConfig().isBlank()) {
            node.put("buttonConfig", po.getButtonConfig());
        }
        if (po.getUserConfig() != null && !po.getUserConfig().isBlank()) {
            node.put("userConfig", po.getUserConfig());
        }
        putIfPresent(node, "defaultForm", po.getDefaultForm());
        putIfPresent(node, "defaultVersion", po.getDefaultVersion());
        return node;
    }

    private static void putIfPresent(ObjectNode node, String key, Object value) {
        if (value == null) return;
        if (value instanceof String s) {
            if (s.isBlank()) return;
        }
        node.putPOJO(key, value);
    }

    public String getStepId() { return stepId; }

    // ============ 步条布局 ============
    public String getPcStepPosition() { return text("pcStepPosition"); }
    public String getPcStepStyle()     { return text("pcStepStyle"); }
    public Integer getShowProcessStepChart() { return integer("showProcessStepChart"); }

    // ============ 区块可见性 ============
    public Integer getShowPublicAtt()      { return integer("showPublicAtt"); }
    public Integer getShowRelatedData()    { return integer("showRelatedData"); }
    public Integer getShowOpinionEdit()    { return integer("showOpinionEdit"); }
    public Integer getShowCustomLabel()    { return integer("showCustomLabel"); }
    public Integer getShowAutographPhoto() { return integer("showAutographPhoto"); }

    // ============ 意见框 ============
    public Integer getShowQuick()             { return integer("showQuick"); }
    public Integer getShowAgree()             { return integer("showAgree"); }
    public Integer getRequiredOption()        { return integer("requiredOption"); }
    public Integer getAgreeRequired()         { return integer("agreeRequired"); }
    public Integer getDisagreeRequired()      { return integer("disagreeRequired"); }
    public Integer getRequiredOpinion()       { return integer("requiredOpinion"); }
    public String  getOpinionStyle()          { return text("opinionStyle"); }
    public String  getOpinionName()           { return text("opinionName"); }
    public String  getOpinionTip()            { return text("opinionTip"); }
    public Integer getBackupOpinionAbled()    { return integer("backupOpinionAbled"); }

    // ============ 宽度 ============
    public Integer getFormWith()       { return integer("formWith"); }
    public Integer getFlowWith()       { return integer("flowWith"); }
    public Integer getPublicFileWith() { return integer("publicFileWith"); }
    public Integer getOpinionWith()    { return integer("opinionWith"); }

    // ============ 表单配置（JSON 字符串） ============
    /** 表单 JSON 字符串（v2.0 的 formConfig 列）；
     *  v3.0 中是 doc.formConfig 字段，必须是字符串 JSON（兼容 v2.0 解析路径） */
    public String getFormConfig() {
        if (doc == null || !doc.has("formConfig") || doc.get("formConfig").isNull()) return null;
        JsonNode n = doc.get("formConfig");
        if (n.isTextual()) return n.asText();
        return n.toString();
    }
    public String getDefaultForm()     { return text("defaultForm"); }
    public String getDefaultVersion()  { return text("defaultVersion"); }

    // ============ 按钮配置（JSON 字符串） ============
    public String getButtonConfig() {
        if (doc == null || !doc.has("buttonConfig") || doc.get("buttonConfig").isNull()) return null;
        JsonNode n = doc.get("buttonConfig");
        if (n.isTextual()) return n.asText();
        return n.toString();
    }

    // ============ 用户解析相关（userConfig JSON 字符串） ============
    /** v3.0 中改为 doc.userConfig；v2 中是独立 user_config 列。getter 返回字符串 JSON 兼容旧调用 */
    public String getUserConfig() {
        if (doc == null || !doc.has("userConfig") || doc.get("userConfig").isNull()) return null;
        JsonNode n = doc.get("userConfig");
        if (n.isTextual()) return n.asText();
        return n.toString();
    }

    // ============ 内部 helpers ============
    private String text(String key) {
        if (doc == null || !doc.has(key) || doc.get(key).isNull()) return null;
        JsonNode n = doc.get(key);
        if (n.isTextual()) {
            String t = n.asText();
            return (t == null || t.isBlank()) ? null : t;
        }
        return n.asText();
    }

    private Integer integer(String key) {
        if (doc == null || !doc.has(key) || doc.get(key).isNull()) return null;
        JsonNode n = doc.get(key);
        if (n.isInt() || n.isLong() || n.isShort() || n.isBigInteger()) return n.intValue();
        if (n.isTextual()) {
            String t = n.asText().trim();
            if (t.isEmpty()) return null;
            try { return Integer.parseInt(t); } catch (NumberFormatException e) { return null; }
        }
        if (n.isBoolean()) return n.asBoolean() ? 1 : 0;
        return null;
    }
}