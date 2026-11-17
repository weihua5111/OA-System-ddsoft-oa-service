package org.flowengine.partner.application.support;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;

import java.util.ArrayList;
import java.util.List;

/**
 * 字符串数组 JSON 文本读写工具（契约 00 卷：JSON 一律 text 列）。
 * 20261116-chenweihua：03 卷授权 regions/lines、门店 lines 均为字符串数组 JSON。
 * 解析失败按空数组兜底并留 warn（与 02 卷明细 JSON 同口径）；序列化经 Jackson 3 ObjectMapper。
 */
@Slf4j
public final class PartnerJsonText {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private PartnerJsonText() {
    }

    /** 解析字符串数组 JSON；空/非法一律返回空列表（可变） */
    public static List<String> readStringList(String json) {
        List<String> out = new ArrayList<>();
        if (StringUtils.isBlank(json)) {
            return out;
        }
        try {
            JsonNode node = OBJECT_MAPPER.readTree(json);
            if (node != null && node.isArray()) {
                for (JsonNode item : node) {
                    if (item != null && item.isTextual()) {
                        out.add(item.asText());
                    }
                }
            }
        } catch (Exception e) {
            log.warn("[伙伴·JSON] 字符串数组解析失败，按空数组处理：{}", e.getMessage());
        }
        return out;
    }

    /** 序列化为字符串数组 JSON；null 按空数组 */
    public static String writeStringList(List<String> values) {
        ArrayNode array = OBJECT_MAPPER.createArrayNode();
        if (values != null) {
            for (String value : values) {
                array.add(value);
            }
        }
        return OBJECT_MAPPER.writeValueAsString(array);
    }
}
