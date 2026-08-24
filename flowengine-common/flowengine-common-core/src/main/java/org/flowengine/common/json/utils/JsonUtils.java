package org.flowengine.common.json.utils;

import cn.hutool.json.JSONUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

/**
 * JSON工具类
 * 使用 Hutool JSONUtil 和 Jackson ObjectMapper 实现
 *
 * @author 陈伟华
 */
public class JsonUtils {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private JsonUtils() {
    }

    /**
     * 将对象转换为JSON字符串
     */
    public static String toJsonString(Object object) {
        if (object == null) {
            return null;
        }
        try {
            return OBJECT_MAPPER.writeValueAsString(object);
        } catch (JsonProcessingException e) {
            return JSONUtil.toJsonStr(object);
        }
    }

    /**
     * 将对象转换为JSON字符串（美化格式）
     */
    public static String toJsonPrettyString(Object object) {
        if (object == null) {
            return null;
        }
        try {
            return OBJECT_MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(object);
        } catch (JsonProcessingException e) {
            return JSONUtil.toJsonPrettyStr(object);
        }
    }

    /**
     * 解析JSON字符串为指定类型对象
     */
    public static <T> T parseObject(String text, Class<T> clazz) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return OBJECT_MAPPER.readValue(text, clazz);
        } catch (JsonProcessingException e) {
            return JSONUtil.toBean(text, clazz);
        }
    }

    /**
     * 解析JSON字符串为List
     */
    public static <T> List<T> parseArray(String text, Class<T> clazz) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return OBJECT_MAPPER.readValue(text,
                OBJECT_MAPPER.getTypeFactory().constructCollectionType(List.class, clazz));
        } catch (JsonProcessingException e) {
            return JSONUtil.toList(text, clazz);
        }
    }

    /**
     * 将对象转换为JSON字节数组
     */
    public static byte[] toJsonByte(Object object) {
        if (object == null) {
            return null;
        }
        try {
            return OBJECT_MAPPER.writeValueAsBytes(object);
        } catch (JsonProcessingException e) {
            return JSONUtil.toJsonStr(object).getBytes();
        }
    }

    /**
     * 检查字符串是否为有效的JSON
     */
    public static boolean isJson(String str) {
        return JSONUtil.isJson(str);
    }

    /**
     * 解析JSON字符串为Map
     */
    public static Map<String, Object> parseMap(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return OBJECT_MAPPER.readValue(text,
                OBJECT_MAPPER.getTypeFactory().constructMapType(Map.class, String.class, Object.class));
        } catch (JsonProcessingException e) {
            return JSONUtil.toBean(text, Map.class);
        }
    }

    /**
     * 解析JSON字符串为Hutool Dict
     */
    public static cn.hutool.core.lang.Dict parseDict(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return JSONUtil.toBean(text, cn.hutool.core.lang.Dict.class);
    }
}
