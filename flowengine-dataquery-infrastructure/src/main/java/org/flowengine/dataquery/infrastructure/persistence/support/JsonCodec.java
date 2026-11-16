package org.flowengine.dataquery.infrastructure.persistence.support;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import org.flowengine.dataquery.domain.value.ColumnDef;
import org.flowengine.dataquery.domain.value.QueryCondition;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * jsonb 列与领域对象之间的编解码（hutool JSON）。
 *
 * <p>20261116-chenweihua：PO 侧 jsonb 一律用 String 承接（配 JsonbTypeHandler），
 * 转换只在这里做一次，避免四个仓储各写一套解析逻辑。
 * 解析失败不抛异常而是回退成空集合 —— 配置列解析不出来时应表现为「没有可选列」，
 * 而不是让整个列表/详情接口 500（历史脏数据不该拖垮页面）。
 */
public final class JsonCodec {

    private JsonCodec() {
    }

    public static List<ColumnDef> readColumns(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return JSONUtil.toList(json, ColumnDef.class);
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    public static String writeColumns(List<ColumnDef> columns) {
        return columns == null ? "[]" : JSONUtil.toJsonStr(columns);
    }

    public static Map<String, String> readVals(String json) {
        Map<String, String> vals = new LinkedHashMap<>();
        if (json == null || json.isBlank()) {
            return vals;
        }
        try {
            JSONObject object = JSONUtil.parseObj(json);
            for (String key : object.keySet()) {
                vals.put(key, object.getStr(key, ""));
            }
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
        return vals;
    }

    public static String writeVals(Map<String, String> vals) {
        return vals == null ? "{}" : JSONUtil.toJsonStr(vals);
    }

    public static List<QueryCondition> readConditions(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return JSONUtil.toList(json, QueryCondition.class);
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    public static String writeConditions(List<QueryCondition> conditions) {
        return conditions == null ? "[]" : JSONUtil.toJsonStr(conditions);
    }
}
