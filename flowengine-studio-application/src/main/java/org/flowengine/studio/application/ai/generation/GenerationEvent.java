package org.flowengine.studio.application.ai.generation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 单个 SSE v2 事件：事件类型 + JSON 对象载荷（键集合与协议契约 v2.json 的 payload schema 一致）。
 * 20261227-chenweihua STUDIO-AI-08 WP2
 */
public record GenerationEvent(GenerationEventType type, Map<String, Object> data) {

    public GenerationEvent {
        Objects.requireNonNull(type, "type");
        data = data == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(data));
    }

    public String name() {
        return type.wireName();
    }

    public static GenerationEvent of(GenerationEventType type, Map<String, Object> data) {
        return new GenerationEvent(type, data);
    }

    /** 便捷构造：kv 必须为偶数个 key/value；value 可为 null（保留键，JSON 输出 null）。 */
    public static GenerationEvent of(GenerationEventType type, Object... kv) {
        if (kv.length % 2 != 0) {
            throw new IllegalArgumentException("事件载荷键值必须成对出现");
        }
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            map.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return new GenerationEvent(type, map);
    }
}
