package org.flowengine.avue.application.support;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 20261003-chenweihua：表单控件类型 → avue column.type 映射
 * <p>
 * 表单侧的控件类型是权威来源（同一个 VARCHAR 列，单选与单行文本在表格里应该长不一样），
 * 因此先按 widgetType 映射；未发布表单没有字段元数据，只能按 dbType 兜底。
 * 认不出的类型统一降级为 input——宁可展示成纯文本，也不要让前端拿到未知 type 渲染失败。
 */
public final class AvueTypeMapping {

    private AvueTypeMapping() {
    }

    private static final Map<String, String> WIDGET_TO_AVUE = new HashMap<>();

    static {
        WIDGET_TO_AVUE.put("input", "input");
        WIDGET_TO_AVUE.put("text", "input");
        WIDGET_TO_AVUE.put("password", "password");
        WIDGET_TO_AVUE.put("textarea", "textarea");
        WIDGET_TO_AVUE.put("editor", "textarea");
        WIDGET_TO_AVUE.put("signature", "textarea");
        WIDGET_TO_AVUE.put("number", "number");
        WIDGET_TO_AVUE.put("integer", "number");
        WIDGET_TO_AVUE.put("slider", "number");
        WIDGET_TO_AVUE.put("date", "date");
        WIDGET_TO_AVUE.put("datetime", "datetime");
        WIDGET_TO_AVUE.put("select", "select");
        WIDGET_TO_AVUE.put("radio", "radio");
        WIDGET_TO_AVUE.put("checkbox", "checkbox");
        WIDGET_TO_AVUE.put("switch", "switch");
        WIDGET_TO_AVUE.put("upload", "upload");
        WIDGET_TO_AVUE.put("uploadMultiple", "upload");
        WIDGET_TO_AVUE.put("user", "select");
        WIDGET_TO_AVUE.put("dept", "select");
        WIDGET_TO_AVUE.put("users", "select");
        WIDGET_TO_AVUE.put("depts", "select");
        WIDGET_TO_AVUE.put("table", "dynamic");
        WIDGET_TO_AVUE.put("tree", "tree");
        WIDGET_TO_AVUE.put("rate", "rate");
        WIDGET_TO_AVUE.put("cascader", "cascader");
        WIDGET_TO_AVUE.put("colorPicker", "color");
        WIDGET_TO_AVUE.put("component", "input");
    }

    private static final Map<String, String> DB_TO_AVUE = new HashMap<>();

    static {
        DB_TO_AVUE.put("JSONB", "dynamic");
        DB_TO_AVUE.put("TIMESTAMP", "datetime");
        DB_TO_AVUE.put("DATE", "date");
        DB_TO_AVUE.put("NUMERIC", "number");
        DB_TO_AVUE.put("BIGINT", "number");
        DB_TO_AVUE.put("INT", "number");
        DB_TO_AVUE.put("TEXT", "textarea");
    }

    /**
     * @param widgetType 表单控件类型（可为空）
     * @param dbType     物理列类型（可为空）
     * @return avue column.type，绝不返回 null
     */
    public static String toAvueType(String widgetType, String dbType) {
        if (widgetType != null && !widgetType.isBlank()) {
            String type = WIDGET_TO_AVUE.get(widgetType.trim().toLowerCase(Locale.ROOT));
            if (type != null) {
                return type;
            }
        }
        if (dbType != null && !dbType.isBlank()) {
            String normalized = dbType.trim().toUpperCase(Locale.ROOT);
            String type = DB_TO_AVUE.get(normalized);
            if (type != null) {
                return type;
            }
        }
        return "input";
    }
}
