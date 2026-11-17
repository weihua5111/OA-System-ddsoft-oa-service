package org.flowengine.partner.procurement.application.support;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 采购域 JSON 数组文本 ↔ 模型列表工具（实体 JSON 列以 String 存储，服务层读写需解析/序列化）。
 * 20261117-chenweihua：用数组 Class（Xxx[].class）反序列化避免 raw List 的 unchecked 警告；
 * 空/非法 JSON → 空可变列表（服务层 upsert 需可变）；序列化空列表 → "[]"。Jackson 3 异常非受检。
 */
public final class ProcurementJsonText {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Logger LOG = LoggerFactory.getLogger(ProcurementJsonText.class);

    private ProcurementJsonText() {
    }

    /** JSON 数组文本 → 可变模型列表（空/非法 → 空列表） */
    public static <T> List<T> readList(String json, Class<T[]> arrayType) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            T[] array = MAPPER.readValue(json, arrayType);
            return array == null ? new ArrayList<>() : new ArrayList<>(Arrays.asList(array));
        } catch (Exception e) {
            LOG.warn("采购 JSON 数组解析失败，按空列表降级：{}", e.getMessage());
            return new ArrayList<>();
        }
    }

    /** 模型列表 → JSON 数组文本（null/空 → "[]"） */
    public static String writeList(List<?> list) {
        if (list == null || list.isEmpty()) {
            return "[]";
        }
        try {
            return MAPPER.writeValueAsString(list);
        } catch (Exception e) {
            LOG.warn("采购 JSON 数组序列化失败，按 [] 降级：{}", e.getMessage());
            return "[]";
        }
    }
}