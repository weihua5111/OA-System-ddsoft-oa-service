package org.flowengine.superform.application.form;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 主表表单的字段索引（标题 → 字段 ID）
 * <p>
 * 超级表单配置里的「标题字段」「折叠字段」存的是**控件标题**（如「子表单」「日期」），
 * 而不是 form-create 的字段 ID（形如 F4gims4mhg8vabc）：
 * 配置页的字段下拉就是用 title 当 value 存下来的。
 * <p>
 * 因此这里把表单规则树展平，建立「标题 → 字段 ID」的映射：
 * <ul>
 *   <li>标题会重复（同一个表单里可以有两个「日期」），取**第一个**匹配项；</li>
 *   <li>字段可能嵌套在 group 里（group 的 props.rule 是子规则数组），要递归展平；</li>
 *   <li>20261109：字段还可能被「布局组件」包着（表格布局 fcTable、卡片、折叠面板、标签页等），
 *       这些容器自身不是业务字段，真实控件在它们的 children 数组（dynamic 则在 children.column）里，
 *       必须一并展开，否则主表单用了表格布局时标题字段/折叠字段会解析不到；</li>
 *   <li>配置里也允许直接写字段 ID，两种写法都认。</li>
 * </ul>
 *
 * 20261108-chenweihua：新增主表表单字段索引。
 */
@Slf4j
public final class SuperFormFieldIndex {

    private SuperFormFieldIndex() {
    }

    /** 展平后的字段：字段 ID → 标题 */
    private final Map<String, String> fieldTitleMap = new LinkedHashMap<>();

    /**
     * 20261110-chenweihua：密码类字段的字段 ID。
     * <p>
     * 密码字段一旦进了「列表列 / 搜索项」，实例列表就会明文展示口令、
     * 而且能按口令搜——这两条都不是业务需要，是把口令摊开给人看。
     * 这里在索引里标出来，列表与搜索项解析时直接剔除。
     */
    private final Set<String> passwordFields = new LinkedHashSet<>();

    /**
     * 解析 formContent（form-create 的 rule/options JSON 字符串）。
     *
     * @param formContent 表单内容 JSON；为空或解析失败时返回空索引
     */
    public static SuperFormFieldIndex parse(String formContent, ObjectMapper objectMapper) {
        SuperFormFieldIndex index = new SuperFormFieldIndex();
        if (StringUtils.isBlank(formContent)) {
            return index;
        }
        try {
            JsonNode root = objectMapper.readTree(formContent);
            JsonNode rule = root == null ? null : root.get("rule");
            if (rule != null && rule.isArray()) {
                index.collect(rule);
            }
        } catch (Exception e) {
            log.warn("[SuperFormFieldIndex] 表单内容解析失败，按空索引处理: {}", e.getMessage());
        }
        return index;
    }

    /** 递归收集规则项（group 的子规则在 props.rule 里，布局容器的子控件在 children 里） */
    private void collect(JsonNode ruleArray) {
        for (JsonNode item : ruleArray) {
            if (item == null || !item.isObject()) {
                continue;
            }
            JsonNode fieldNode = item.get("field");
            JsonNode titleNode = item.get("title");
            if (fieldNode != null && fieldNode.isTextual() && !fieldNode.asText().isBlank()) {
                String field = fieldNode.asText();
                String title = titleNode != null && titleNode.isTextual() ? titleNode.asText() : null;
                // 同一标题可能出现多次（设计器允许），保留第一个出现的
                fieldTitleMap.putIfAbsent(field, title);
                if (isPasswordRule(item)) {
                    passwordFields.add(field);
                }
            }
            JsonNode props = item.get("props");
            if (props != null && props.isObject()) {
                JsonNode children = props.get("rule");
                if (children != null && children.isArray()) {
                    collect(children);
                }
            }
            // 20261109：布局容器（表格布局 fcTable / 卡片 / 折叠面板 / 标签页等）自身没有 field/title，
            // 真实控件放在 children 数组里；dynamic 的 children 是对象，控件在 children.column 里。
            // 不展开这两处，主表单用了表格布局时标题字段/折叠字段会解析不到。
            JsonNode childNodes = item.get("children");
            if (childNodes != null) {
                if (childNodes.isArray()) {
                    collect(childNodes);
                } else if (childNodes.isObject()) {
                    JsonNode column = childNodes.get("column");
                    if (column != null && column.isArray()) {
                        collect(column);
                    }
                }
            }
        }
    }

    /**
     * 是否是密码类规则项。
     * <p>
     * form-create 的密码框有两种写法：独立的 password 控件（type=password），
     * 或普通 input 控件把 props.type 设成 password（设计器里「密码输入框」就是这种）。
     */
    private static boolean isPasswordRule(JsonNode item) {
        JsonNode typeNode = item.get("type");
        if (typeNode != null && typeNode.isTextual() && "password".equalsIgnoreCase(typeNode.asText())) {
            return true;
        }
        JsonNode props = item.get("props");
        if (props != null && props.isObject()) {
            JsonNode propsType = props.get("type");
            return propsType != null && propsType.isTextual() && "password".equalsIgnoreCase(propsType.asText());
        }
        return false;
    }

    /**
     * 按标题或字段 ID 找字段 ID。
     *
     * @param titleOrField 配置里存的标题（也允许直接是字段 ID）
     * @return 匹配到的字段 ID；没有匹配时返回 null
     */
    public String fieldOf(String titleOrField) {
        if (StringUtils.isBlank(titleOrField)) {
            return null;
        }
        String key = titleOrField.trim();
        // ① 直接就是字段 ID
        if (fieldTitleMap.containsKey(key)) {
            return key;
        }
        // ② 按标题匹配（取第一个）
        for (Map.Entry<String, String> entry : fieldTitleMap.entrySet()) {
            if (entry.getValue() != null && entry.getValue().trim().equals(key)) {
                return entry.getKey();
            }
        }
        return null;
    }

    /** 取某字段的标题 */
    public String titleOf(String field) {
        return fieldTitleMap.get(field);
    }

    /**
     * 是否是密码类字段。
     * <p>
     * 20261110-chenweihua：列表列与搜索项要排除它——口令明文进列表/可被搜，
     * 都不是业务需要。
     */
    public boolean isPasswordField(String field) {
        return field != null && passwordFields.contains(field);
    }

    /** 索引里的全部字段（保持规则顺序） */
    public List<String> allFields() {
        return new ArrayList<>(fieldTitleMap.keySet());
    }

    public boolean isEmpty() {
        return fieldTitleMap.isEmpty();
    }
}
