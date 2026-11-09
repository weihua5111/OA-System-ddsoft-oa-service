package org.flowengine.application.form.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.application.form.dto.FormFieldVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20260706-陈伟华-表单设计 JSON 解析工具
 * <p>
 * 用于把表单设计器保存的 JSON 内容（{@code form_content} 字段）解析为字段列表，
 * 供 {@code /admin/formDesign/getFormFields} 接口输出。
 * </p>
 *
 * <p>
 * 字段解析规则（兼容历史 jeespring-formdesign）：
 * <ul>
 *   <li>顶层 JSON 结构可以是 {@code { formType, column, group, table }}，{@code formType} 支持
 *       {@code tabs / group / table / 默认普通表单}</li>
 *   <li>每个字段对象至少包含 {@code prop / label / type}，可选 {@code parentId / readonly / display / required}</li>
 *   <li>{@code dynamic} 类型字段会把 {@code children.column} 中的子字段"摊平"输出，
 *       子字段的 {@code parentId} 指向上级字段的 {@code prop}</li>
 *   <li>布局型容器（表格布局 {@code fcTable} / 卡片 / 折叠面板 / 标签页等）自身不是业务字段，
 *       会递归展开其 {@code children} 数组里的子控件（20261109 新增，修复布局组件内字段丢失）</li>
 *   <li>{@code font / title} 类型视为纯展示元素，跳过</li>
 *   <li>{@code prop} 或 {@code label} 缺失的字段跳过</li>
 * </ul>
 * </p>
 *
 * @author 陈伟华
 */
public final class FormFieldParser {

    private static final Logger log = LoggerFactory.getLogger(FormFieldParser.class);

    /** 需要跳过、不算作业务字段的展示型控件 */
    private static final String TYPE_FONT = "font";
    private static final String TYPE_TITLE = "title";
    /** 动态表格控件，里面 children.column 才是真实字段 */
    private static final String TYPE_DYNAMIC = "dynamic";

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private FormFieldParser() {
        // 工具类，不允许实例化
    }

    /**
     * 解析表单 JSON 内容，返回扁平的字段列表。
     *
     * @param content 表单设计器保存的 JSON 字符串
     * @return 字段列表（顺序：先顶层 column，再 group 子字段，再 tabs 子字段，最后 table 子字段）
     */
    public static List<FormFieldVO> parse(String content) {
        if (content == null || content.trim().isEmpty()) {
            log.warn("[FormFieldParser] 表单内容为空，直接返回空列表");
            return Collections.emptyList();
        }

        JsonNode root;
        try {
            root = MAPPER.readTree(content);
        } catch (Exception ex) {
            log.warn("[FormFieldParser] 表单内容不是合法 JSON，返回空列表: {}", ex.getMessage());
            return Collections.emptyList();
        }
        if (root == null || !root.isObject()) {
            log.warn("[FormFieldParser] 表单内容根节点不是 JSON 对象，返回空列表");
            return Collections.emptyList();
        }

        // 按区域归类保存，最后再统一扁平化为 List<FormFieldVO>
        // key = 区域前缀（用于给分组/tabs 内的字段拼 label 前缀），value = 该区域下的字段原始数组
        Map<String, List<JsonNode>> regions = new LinkedHashMap<>();
        JsonNode formType = root.get("formType");
        // 数据库实际存的 form_content 是 { rule: [...], options: {...} } 结构，
        // 不带 formType 也不带 column/group/tabs。先在这里识别 rule 字段。
        JsonNode ruleArr = root.get("rule");
        if (ruleArr != null && ruleArr.isArray() && ruleArr.size() > 0) {
            regions.put("common", collectColumns(ruleArr));
        } else if (formType == null || formType.isNull()) {
            // 普通表单：column 放根区域，再递归 group
            regions.put("common", collectColumns(root.get("column")));
            collectGroupColumns(regions, root);
        } else {
            String type = formType.asText("");
            switch (type) {
                case "tabs":
                    collectTabsColumns(regions, root.get("column"));
                    break;
                case "group":
                    collectGroupColumns(regions, root);
                    break;
                case "table":
                    collectTableColumns(regions, root.get("table"));
                    break;
                default:
                    // 未知 formType 兜底：按普通表单处理，避免丢字段
                    regions.put("common", collectColumns(root.get("column")));
                    collectGroupColumns(regions, root);
                    break;
            }
        }

        // 把每个区域内的字段摊平（处理 dynamic 子字段），并组装为 FormFieldVO
        // 修复：原本直接调 toField()，但遇到 dynamic 这种"容器型"控件时 toField
        // 会返回 null（容器自身的 prop/label 不算业务字段），导致所有 dynamic 子字段都被丢弃。
        // 这里必须调 flatten()，flatten 会先尝试 toField，失败时再下钻 children.column。
        List<FormFieldVO> result = new ArrayList<>();
        for (Map.Entry<String, List<JsonNode>> entry : regions.entrySet()) {
            String labelPrefix = entry.getKey();
            result.addAll(flatten(entry.getValue(), labelPrefix));
        }
        return result;
    }

    /**
     * 把一个字段节点转换为 {@link FormFieldVO}；遇到 {@code dynamic} 控件时，
     * 把 {@code children.column} 中的子字段也一并展开。
     *
     * @param node        字段节点
     * @param labelPrefix 区域前缀（如 "基本信息#"），用于拼接到子字段 label 前
     * @return 单个字段 VO；如果该节点应当跳过（展示型 / 缺 prop 或 label）则返回 null
     */
    private static FormFieldVO toField(JsonNode node, String labelPrefix) {
        if (node == null || !node.isObject()) {
            return null;
        }
        String type = textOrEmpty(node, "type");
        if (TYPE_FONT.equals(type) || TYPE_TITLE.equals(type)) {
            return null;
        }
        // 兼容两套 schema：
        //   1) form-generator 风格： prop / label / required / readonly
        //   2) form-design 数据库实际存的：field / title / $required
        String prop = textOrEmpty(node, "prop");
        if (prop.isEmpty()) {
            prop = textOrEmpty(node, "field");
        }
        String label = textOrEmpty(node, "label");
        if (label.isEmpty()) {
            label = textOrEmpty(node, "title");
        }
        if (prop.isEmpty() || label.isEmpty()) {
            return null;
        }

        String fullLabel = isCommonRegion(labelPrefix) ? label : labelPrefix + label;
        FormFieldVO vo = new FormFieldVO();
        vo.setFieldId(prop);
        vo.setFieldName(fullLabel);
        vo.setFieldType(type);
        vo.setParentId(textOrEmpty(node, "parentId"));
        // 数据库版字段命名是 $required / $disabled 等加 $ 前缀的
        boolean required = boolOrFalse(node, "required") || boolOrFalse(node, "$required");
        boolean readonly = boolOrFalse(node, "readonly") || boolOrFalse(node, "disabled") || boolOrFalse(node, "$disabled");
        boolean display = boolOrFalse(node, "display") || (!node.has("hidden") || !boolOrFalse(node, "hidden"));
        vo.setReadonly(readonly);
        vo.setDisplay(display);
        vo.setRequired(required);
        return vo;
    }

    /**
     * 把 column 数组中的每个字段摊平：遇到 dynamic 时展开 children.column，
     * 遇到布局型容器（fcTable 等）时递归展开 children 数组。
     */
    private static List<FormFieldVO> flatten(List<JsonNode> nodes, String labelPrefix) {
        List<FormFieldVO> out = new ArrayList<>();
        if (nodes == null) {
            return out;
        }
        for (JsonNode node : nodes) {
            FormFieldVO vo = toField(node, labelPrefix);
            if (vo != null) {
                out.add(vo);
                continue;
            }
            // toField 返回 null 通常意味着是 dynamic / font / title / 布局容器之类的"容器"
            if (node == null || !node.isObject()) {
                continue;
            }
            if (TYPE_DYNAMIC.equals(textOrEmpty(node, "type"))) {
                JsonNode children = node.get("children");
                if (children != null && children.isObject()) {
                    JsonNode childColumns = children.get("column");
                    String parentLabel = textOrEmpty(node, "label");
                    String parentProp = textOrEmpty(node, "prop");
                    for (JsonNode child : collectColumns(childColumns)) {
                        // 子字段带上父级 label 前缀，并把 parentId 指向父级 prop
                        if ((child == null || !child.isObject())) {
                            continue;
                        }
                        if (child.get("label") != null) {
                            String childLabel = child.get("label").asText("");
                            ((com.fasterxml.jackson.databind.node.ObjectNode) child)
                                    .put("label", parentLabel + "-" + childLabel);
                        }
                        if (!parentProp.isEmpty() && child.get("parentId") == null) {
                            ((com.fasterxml.jackson.databind.node.ObjectNode) child)
                                    .put("parentId", parentProp);
                        }
                        FormFieldVO childVo = toField(child, labelPrefix);
                        if (childVo != null) {
                            out.add(childVo);
                        }
                    }
                }
                continue;
            }
            // 【布局组件】容器（表格布局 fcTable / 卡片 / 折叠面板 / 标签页等）自身没有 field/title，
            // 真正录入的控件直接放在它的 children 数组里。20261109 修复：之前只处理 dynamic，
            // 导致「表格布局」里的字段全部丢失（步骤设置里绑定该表单后字段列表为空）。
            JsonNode childNodes = node.get("children");
            if (childNodes != null && childNodes.isArray()) {
                out.addAll(flatten(collectColumns(childNodes), labelPrefix));
            }
        }
        return out;
    }

    private static List<JsonNode> collectColumns(JsonNode columnNode) {
        List<JsonNode> list = new ArrayList<>();
        if (columnNode != null && columnNode.isArray()) {
            columnNode.forEach(n -> list.add(n));
        }
        return list;
    }

    /**
     * 把根 JSON 上的 {@code group} 字段拆成多个区域，每个 group 一个 key（label + 索引）。
     */
    private static void collectGroupColumns(Map<String, List<JsonNode>> regions, JsonNode root) {
        JsonNode groupArr = root.get("group");
        if (groupArr == null || !groupArr.isArray()) {
            return;
        }
        for (int i = 0; i < groupArr.size(); i++) {
            JsonNode group = groupArr.get(i);
            if (group == null || !group.isObject()) {
                continue;
            }
            String groupLabel = textOrEmpty(group, "label");
            regions.put(groupLabel + "#" + i, collectColumns(group.get("column")));
        }
    }

    /**
     * 解析 tabs 表单：
     * <pre>
     * column: [
     *   { label, option: { formType: 'group' | 'default', group?: [...], column?: [...] } }
     * ]
     * </pre>
     */
    private static void collectTabsColumns(Map<String, List<JsonNode>> regions, JsonNode tabsNode) {
        if (tabsNode == null || !tabsNode.isArray()) {
            return;
        }
        for (int i = 0; i < tabsNode.size(); i++) {
            JsonNode tab = tabsNode.get(i);
            if (tab == null || !tab.isObject()) {
                continue;
            }
            String tabLabel = textOrEmpty(tab, "label");
            JsonNode option = tab.get("option");
            if (option == null || !option.isObject()) {
                continue;
            }
            String optionFormType = textOrEmpty(option, "formType");
            if ("group".equals(optionFormType)) {
                JsonNode groupArr = option.get("group");
                if (groupArr != null && groupArr.isArray()) {
                    for (int j = 0; j < groupArr.size(); j++) {
                        JsonNode g = groupArr.get(j);
                        if (g == null || !g.isObject()) {
                            continue;
                        }
                        String gLabel = textOrEmpty(g, "label");
                        regions.put(tabLabel + "-" + gLabel + "#" + i, collectColumns(g.get("column")));
                    }
                }
            } else {
                regions.put(tabLabel + "#" + i, collectColumns(option.get("column")));
            }
        }
    }

    /**
     * 解析 table 表单：{@code table: [ [column...], [column...], ... ]}
     */
    private static void collectTableColumns(Map<String, List<JsonNode>> regions, JsonNode tableNode) {
        if (tableNode == null || !tableNode.isArray()) {
            return;
        }
        for (int j = 0; j < tableNode.size(); j++) {
            JsonNode row = tableNode.get(j);
            if (row == null || !row.isArray()) {
                continue;
            }
            List<JsonNode> merged = new ArrayList<>();
            for (int k = 0; k < row.size(); k++) {
                JsonNode cell = row.get(k);
                if (cell == null || !cell.isObject()) {
                    continue;
                }
                merged.addAll(collectColumns(cell.get("column")));
            }
            regions.put("common#" + j, merged);
        }
    }

    private static String textOrEmpty(JsonNode node, String field) {
        if (node == null) {
            return "";
        }
        JsonNode v = node.get(field);
        if (v == null || v.isNull()) {
            return "";
        }
        return v.asText("");
    }

    private static Boolean boolOrFalse(JsonNode node, String field) {
        if (node == null) {
            return Boolean.FALSE;
        }
        JsonNode v = node.get(field);
        if (v == null || v.isNull()) {
            return Boolean.FALSE;
        }
        return v.asBoolean(false);
    }

    private static boolean isCommonRegion(String region) {
        return region == null || region.isEmpty() || region.startsWith("common") || region.startsWith("common#");
    }
}