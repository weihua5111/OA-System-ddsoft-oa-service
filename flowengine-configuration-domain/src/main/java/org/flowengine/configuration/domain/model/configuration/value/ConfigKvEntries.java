package org.flowengine.configuration.domain.model.configuration.value;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * B 组业务配置 KV 列表条目值对象。
 *
 * <p>承载成员渠道/通讯录/APP 首页选项卡/登录链接/APP 引导页等「JSON 数组落 KV」
 * 配置的纯规则：id 兼容比较（前端字符串/数字两种类型）、按 type 过滤、
 * 按 id upsert（替换首个匹配，未命中追加，空白 id 由调用方生成器补雪花 id）、
 * 按 id 删除（移除全部同 id 项）。原先应用服务 saveMemberChannl/saveAddress/
 * upsertListItem 三处同构循环与 removeListItem 收进本值对象，单一真源。
 *
 * <p>id 生成器以 {@link LongSupplier} 传入，领域层不依赖 MyBatis-Plus 的 IdWorker；
 * 包装原列表就地改写，与应用层原先「读列表→原地改→整体写回」的语义一致。
 */
public final class ConfigKvEntries {

    private final List<Map<String, Object>> entries;

    private ConfigKvEntries(List<Map<String, Object>> entries) {
        this.entries = entries;
    }

    /** 包装原列表（null 视为空列表）；upsert/删除直接作用于原列表 */
    public static ConfigKvEntries of(List<Map<String, Object>> entries) {
        return new ConfigKvEntries(entries == null ? new ArrayList<>() : entries);
    }

    public List<Map<String, Object>> toList() {
        return entries;
    }

    /** id 比较（兼容前端字符串/数字两种类型）；任一为 null 不视为同一项 */
    public static boolean sameId(Object a, Object b) {
        if (a == null || b == null) {
            return false;
        }
        return String.valueOf(a).equals(String.valueOf(b));
    }

    /** 按 type 字段过滤；type 为 null 或缺键不入任何桶；数字 type 按字符串匹配 */
    public List<Map<String, Object>> filterByType(String type) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> item : entries) {
            Object t = item.get("type");
            if (t != null && String.valueOf(t).equals(type)) {
                result.add(item);
            }
        }
        return result;
    }

    /**
     * 按 id upsert：替换首个同 id 项；未命中则追加。
     * id 为 null 或空白时由调用方传入的生成器补雪花 id（仅此时才调用生成器）。
     */
    public void applyUpsert(Map<String, Object> body, LongSupplier idGenerator) {
        Object id = body.get("id");
        for (int i = 0; i < entries.size(); i++) {
            if (sameId(entries.get(i).get("id"), id)) {
                entries.set(i, body);
                return;
            }
        }
        if (id == null || String.valueOf(id).isBlank()) {
            body.put("id", idGenerator.getAsLong());
        }
        entries.add(body);
    }

    /** 按 id 移除全部同 id 项，返回是否移除到内容；null id 不移除任何项 */
    public boolean removeById(Object id) {
        if (id == null) {
            return false;
        }
        return entries.removeIf(item -> sameId(item.get("id"), id));
    }

    /** 解析后的 JSON 值强转为字符串键对象列表；非列表/非 Map 元素跳过，恒返回列表 */
    public static List<Map<String, Object>> resolveStringMapList(Object value) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (value instanceof List<?> raw) {
            for (Object item : raw) {
                if (item instanceof Map<?, ?> m) {
                    Map<String, Object> copy = new HashMap<>();
                    m.forEach((k, v) -> copy.put(String.valueOf(k), v));
                    result.add(copy);
                }
            }
        }
        return result;
    }

    /** null 保持 null，其余 String.valueOf（数字/布尔转字符串） */
    public static String resolveString(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}