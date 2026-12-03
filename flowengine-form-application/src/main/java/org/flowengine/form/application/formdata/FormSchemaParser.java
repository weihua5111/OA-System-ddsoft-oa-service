package org.flowengine.form.application.formdata;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.form.infrastructure.persistence.po.FrmPhysicalTablePO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Schema 解析器
 *
 * 解析源：
 *   1. form_design_content.form_content (form-design v4 JSON)
 *   2. fe_wf_model.form_json (流程内置表单 JSON)
 *
 * 解析目标：{@link FormSchema}（统一的字段定义）
 *
 */
@Service
public class FormSchemaParser {

    private static final Logger log = LoggerFactory.getLogger(FormSchemaParser.class);

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    @Autowired
    public FormSchemaParser(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * 从 form_design_content 解析（按 formId + version）
     *
     * 注：formName 通过 formDesign 表查（formName 比 formContent 稳定），
     *     这样保证 COMMENT ON TABLE 不依赖 content 内容
     */
    public FormSchema parseFromFormDesign(Integer formId, Integer version) {
        try {
            String sql = "SELECT form_content FROM form_design_content WHERE form_id = ? AND form_version = ? AND del_flag = 0";
            List<String> list = jdbcTemplate.queryForList(sql, String.class, formId, version);
            if (list.isEmpty()) {
                throw new IllegalArgumentException("form_design_content 不存在: formId=" + formId + ", version=" + version);
            }
            String formName = queryFormName(formId);
            return parseFormContentJson(list.get(0), formId, version, formName);
        } catch (Exception e) {
            log.error("[FormSchemaParser] parseFromFormDesign 失败: formId={}, version={}", formId, version, e);
            // 包成 RuntimeException 但保留消息
            throw new RuntimeException("表单 schema 解析失败: " + e.getMessage(), e);
        }
    }

    /**
     * 查 form_name（用于表 COMMENT）
     */
    private String queryFormName(Integer formId) {
        try {
            List<String> names = jdbcTemplate.queryForList(
                "SELECT form_name FROM form_design WHERE form_id = ?",
                String.class, formId
            );
            if (names.isEmpty() || names.get(0) == null) {
                return "form_" + formId;
            }
            return names.get(0);
        } catch (Exception e) {
            log.warn("[FormSchemaParser] queryFormName 失败: formId={}, err={}", formId, e.getMessage());
            return "form_" + formId;
        }
    }

    /**
     * 直接解析 formContent JSON（避免读 DB 竞态，用于设计器 hook）
     *
     * 用途：表单发布/编辑后，前端把 formContent 字符串直接传进来解析，
     *       保证 async 线程不读不到尚未 commit 的内容。
     */
    public FormSchema parseFromFormContentJson(Integer formId, Integer version, String formContentJson) {
        try {
            String formName = queryFormName(formId);
            return parseFormContentJson(formContentJson, formId, version, formName);
        } catch (Exception e) {
            log.error("[FormSchemaParser] parseFromFormContentJson 失败: formId={}, version={}", formId, version, e);
            throw new RuntimeException("表单 schema 解析失败: " + e.getMessage(), e);
        }
    }

    /**
     * 从 fe_wf_model.form_json 解析（按 modelKey + version）
     * form_json 通常是空字符串，此时返回空 schema（流程无表单字段）
     */
    public FormSchema parseFromWfModel(String modelKey, Integer version) {
        try {
            String sql = "SELECT form_json, model_name FROM fe_wf_model WHERE model_key = ? AND version = ? AND del_flag = 0";
            List<Map<String, Object>> list = jdbcTemplate.queryForList(sql, modelKey, version);
            if (list.isEmpty()) {
                throw new IllegalArgumentException("fe_wf_model 不存在: modelKey=" + modelKey + ", version=" + version);
            }
            String formJson = (String) list.get(0).get("form_json");
            String modelName = (String) list.get(0).get("model_name");
            if (formJson == null || formJson.isBlank()) {
                log.info("[FormSchemaParser] fe_wf_model.form_json 为空，模型无表单字段: modelKey={}", modelKey);
                FormSchema schema = new FormSchema();
                schema.setFormKey(deriveFormKeyFromModelKey(modelKey));
                schema.setFormVersion(version);
                schema.setFormName(modelName);
                schema.setFields(Collections.emptyList());
                return schema;
            }
            return parseFormContentJson(formJson, null, version, modelName);
        } catch (Exception e) {
            log.error("[FormSchemaParser] parseFromWfModel 失败: modelKey={}, version={}", modelKey, version, e);
            throw new RuntimeException("表单 schema 解析失败: " + e.getMessage(), e);
        }
    }

    /**
     * 从 formKey + version 解析（已在元数据表里的）
     * 注：元数据表的 schema_json 是已存的字段列表快照
     */
    public FormSchema loadFromMetadata(FrmPhysicalTablePO po) {
        FormSchema schema = new FormSchema();
        schema.setFormKey(po.getFormKey());
        schema.setFormVersion(po.getFormVersion());
        schema.setFormName(po.getTableComment());
        List<FormSchema.FieldSchema> fields = new ArrayList<>();
        if (po.getSchemaJson() != null) {
            for (Map<String, Object> m : po.getSchemaJson()) {
                FormSchema.FieldSchema f = new FormSchema.FieldSchema();
                f.setFieldName((String) m.get("fieldName"));
                f.setTitle((String) m.get("title"));
                f.setWidgetType((String) m.get("widgetType"));
                f.setDbType((String) m.get("dbType"));
                f.setDbLength(asInt(m.get("dbLength")));
                f.setDbDecimal(asInt(m.get("dbDecimal")));
                f.setNullable(asInt(m.get("nullable")));
                // 行级子表物理化：快照回读 physical / subFields（保持后续 DDL/级联不漂移）
                Object physical = m.get("physical");
                f.setPhysical(Boolean.TRUE.equals(physical) ? Boolean.TRUE : Boolean.FALSE);
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> subMeta = (List<Map<String, Object>>) m.get("subFields");
                if (subMeta != null && !subMeta.isEmpty()) {
                    List<FormSchema.FieldSchema> subs = new ArrayList<>();
                    for (Map<String, Object> sm : subMeta) {
                        FormSchema.FieldSchema s = new FormSchema.FieldSchema();
                        s.setFieldName((String) sm.get("fieldName"));
                        s.setTitle((String) sm.get("title"));
                        s.setWidgetType((String) sm.get("widgetType"));
                        s.setDbType((String) sm.get("dbType"));
                        s.setDbLength(asInt(sm.get("dbLength")));
                        s.setDbDecimal(asInt(sm.get("dbDecimal")));
                        s.setNullable(asInt(sm.get("nullable")));
                        subs.add(s);
                    }
                    f.setSubFields(subs);
                }
                fields.add(f);
            }
        }
        schema.setFields(fields);
        return schema;
    }

    /**
     * 解析 form-designer v4 的 form_content JSON
     * 格式：{"rule":[{type, field, title, ...}, ...], "options":{...}}
     *
     * 健壮性：
     *   - 字段名重复 → 保留第一个，跳过后续重复（防止 DDL 主键冲突）
     *   - 字段名/类型为空 → 跳过
     *   - ruleNode 不是数组 → 当作空 fields
     *
     * 20261203-chenweihua：字段收集改为整棵 rule 树递归。
     * 原实现只遍历 rule 顶层节点，设计器用 fcRow/col 排版后字段全部藏在容器的
     * children 里——表现为增量同步"看不到"容器内字段：新加字段不建列
     * （保存被静默丢弃、刷新后回显丢失），旧字段被误标 RETIRED。
     * 遍历路径与前端渲染器一致：children / props.rule / rule 逐层下钻。
     */
    FormSchema parseFormContentJson(String formContentJson, Integer formId, Integer version, String formName) throws Exception {
        JsonNode root = objectMapper.readTree(formContentJson);
        JsonNode ruleNode = root.get("rule");

        FormSchema schema = new FormSchema();
        schema.setFormId(formId);
        schema.setFormVersion(version);
        schema.setFormName(formName);
        // 默认 formKey：form_design 用 form_design.form_id 派生
        schema.setFormKey(formId != null ? "fd_" + formId : "unknown");

        List<FormSchema.FieldSchema> fields = new ArrayList<>();
        Set<String> seenFieldNames = new HashSet<>();
        collectFieldNodes(ruleNode, fields, seenFieldNames, 0);
        schema.setFields(fields);
        return schema;
    }

    /**
     * 递归收集 rule 树里的字段定义（含行级子表 tableForm 的子字段）。
     *
     * @return 递归处理后的下一个 ordinal（字段序号跨层级连续）
     */
    private int collectFieldNodes(JsonNode list, List<FormSchema.FieldSchema> fields,
                                  Set<String> seenFieldNames, int ord) {
        if (list == null || !list.isArray()) return ord;
        for (JsonNode f : list) {
            if (f == null || f.isNull() || !f.isObject()) continue;
            String widgetType = textOrNull(f, "type");

            // 行级子表物理化：tableForm 的内部字段不进主表 schema。
            //   physical:true → 子字段走 parseTableFormSubFields 建子表；
            //   非 physical → 整组数据落主表单个 JSONB 列，内部字段同样不建列。
            //   两种情况都不再往 tableForm 的 children 里递归。
            if ("tableForm".equals(widgetType)) {
                String field = textOrNull(f, "field");
                if (field == null || field.isBlank()) continue;
                if (!seenFieldNames.add(field)) {
                    log.warn("[FormSchemaParser] 字段名重复跳过: {}", field);
                    continue;
                }
                String propsType = propsTypeOf(f);
                String[] dbTypeInfo = FormTableManagerService.widgetToDbType(widgetType, propsType);
                FormSchema.FieldSchema fs = new FormSchema.FieldSchema();
                fs.setFieldName(field);
                fs.setTitle(textOrNull(f, "title"));
                fs.setWidgetType(widgetType);
                fs.setDbType(dbTypeInfo[0]);
                fs.setDbLength(parseInt(dbTypeInfo[1], 255));
                fs.setDbDecimal(parseInt(dbTypeInfo[2], 0));
                fs.setNullable(f.path("$required").asBoolean(false) ? 0 : 1);
                fs.setOrdinal(ord++);
                if (f.path("physical").asBoolean(false)) {
                    fs.setPhysical(Boolean.TRUE);
                    fs.setSubFields(parseTableFormSubFields(f.path("children")));
                } else {
                    fs.setPhysical(Boolean.FALSE);
                }
                fields.add(fs);
                continue;
            }

            // 普通字段节点（布局容器 fcRow/col 等没有 field，自然被跳过）
            String field = textOrNull(f, "field");
            if (field != null && !field.isBlank()) {
                if (widgetType == null || widgetType.isBlank()) widgetType = "input";
                // 重复字段跳过（防止主键冲突）
                if (!seenFieldNames.add(field)) {
                    log.warn("[FormSchemaParser] 字段名重复跳过: {}", field);
                } else {
                    // 透传 props.type，让映射表能识别控件内部形态。
                    // 实测：form-create 的 input 靠 props.type 区分 textarea/password，
                    // datePicker 靠 props.type 区分 date/datetimerange。不透传会把
                    // 多行文本建成 VARCHAR(255) 造成截断、把区间选择建成单值列。
                    String[] dbTypeInfo = FormTableManagerService.widgetToDbType(widgetType, propsTypeOf(f));
                    FormSchema.FieldSchema fs = new FormSchema.FieldSchema();
                    fs.setFieldName(field);
                    fs.setTitle(textOrNull(f, "title"));
                    fs.setWidgetType(widgetType);
                    fs.setDbType(dbTypeInfo[0]);
                    fs.setDbLength(parseInt(dbTypeInfo[1], 255));
                    fs.setDbDecimal(parseInt(dbTypeInfo[2], 0));
                    // $required: true → nullable = 0
                    fs.setNullable(f.path("$required").asBoolean(false) ? 0 : 1);
                    fs.setOrdinal(ord++);
                    fs.setPhysical(Boolean.FALSE);
                    fields.add(fs);
                }
            }

            // 布局容器下钻：fcRow/col 的 children、分组/子表单的 props.rule / rule
            ord = collectFieldNodes(f.path("children"), fields, seenFieldNames, ord);
            ord = collectFieldNodes(f.path("props").path("rule"), fields, seenFieldNames, ord);
            ord = collectFieldNodes(f.path("rule"), fields, seenFieldNames, ord);
        }
        return ord;
    }

    /** 取 props.type（缺失/空一律返回 null），供 widgetToDbType 识别控件内部形态。 */
    private String propsTypeOf(JsonNode f) {
        JsonNode t = f.path("props").path("type");
        return t.isMissingNode() || t.isNull() ? null : t.asText();
    }

    private String textOrNull(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return v == null || v.isNull() ? null : v.asText();
    }

    /**
     * 行级子表物理化：解析 tableForm 子表内部字段
     *
     * form_content 结构（form-create v4）：
     *   rule.children[] = tableFormColumn（一列一个容器，props.label 为列标题）
     *   tableFormColumn.children[] = 该列内的实际字段 rule（input/number/...）
     *
     * 语义：
     *   - 一个列内可放多个字段，跨列字段名重复时保留第一个（与主表单解析一致）
     *   - 子字段同样走 widgetToDbType 映射与 $required → nullable 规则
     *
     * @param childrenNode tableForm 的 children 节点
     * @return 子表字段列表（空 = 无有效字段）
     */
    private List<FormSchema.FieldSchema> parseTableFormSubFields(JsonNode childrenNode) {
        List<FormSchema.FieldSchema> subs = new ArrayList<>();
        if (childrenNode == null || !childrenNode.isArray()) {
            return subs;
        }
        Set<String> seen = new HashSet<>();
        for (JsonNode column : childrenNode) {
            JsonNode colChildren = column.path("children");
            if (!colChildren.isArray()) continue;
            for (JsonNode sub : colChildren) {
                String field = textOrNull(sub, "field");
                if (field == null || field.isBlank()) continue;
                // 跨列去重：同一子表内字段名必须唯一（DDL 列冲突防护）
                if (!seen.add(field)) {
                    log.warn("[FormSchemaParser] 子表字段重复跳过: {}", field);
                    continue;
                }
                String sw = textOrNull(sub, "type");
                if (sw == null || sw.isBlank()) sw = "input";

                // 子表内部同样透传 props.type
                String subPropsType = sub.path("props").path("type").isMissingNode()
                    || sub.path("props").path("type").isNull()
                    ? null : sub.path("props").path("type").asText();

                String[] info = FormTableManagerService.widgetToDbType(sw, subPropsType);
                FormSchema.FieldSchema s = new FormSchema.FieldSchema();
                s.setFieldName(field);
                s.setTitle(textOrNull(sub, "title"));
                s.setWidgetType(sw);
                s.setDbType(info[0]);
                s.setDbLength(parseInt(info[1], 255));
                s.setDbDecimal(parseInt(info[2], 0));
                s.setNullable(sub.path("$required").asBoolean(false) ? 0 : 1);
                subs.add(s);
            }
        }
        return subs;
    }

    private int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s);
        } catch (Exception e) {
            return def;
        }
    }

    private Integer asInt(Object o) {
        if (o == null) return null;
        if (o instanceof Number) return ((Number) o).intValue();
        try {
            return Integer.parseInt(o.toString());
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * modelKey → formKey（派生）
     * model_<random> → m_<random 的 hash 短码>
     */
    public static String deriveFormKeyFromModelKey(String modelKey) {
        if (modelKey == null || modelKey.isBlank()) return "unknown";
        String key = modelKey.toLowerCase();
        if (key.startsWith("model_")) {
            key = "m_" + key.substring(6);
        }
        if (key.length() > 30) {
            // 超长截断加 hash
            String hash = FormTableManagerService.shortHash(modelKey);
            key = key.substring(0, 25) + "_" + hash;
        }
        return key.replaceAll("[^a-z0-9_]", "_");
    }
}