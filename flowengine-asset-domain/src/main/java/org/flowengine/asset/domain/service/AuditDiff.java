package org.flowengine.asset.domain.service;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 字段级差异。20261219-chenweihua：敏感字段只记「是否变更」，
 * 审计表是审计员可读的，不能成为金额原值的第二份副本。
 */
public final class AuditDiff {

    private static final String REDACTED = "***";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private AuditDiff() {
    }

    public static String diff(Map<String, Object> before, Map<String, Object> after, Set<String> sensitiveFields) {
        List<Map<String, Object>> changes = new ArrayList<>();
        Map<String, Object> source = before == null ? Map.of() : before;
        Map<String, Object> target = after == null ? Map.of() : after;
        Set<String> keys = new LinkedHashSet<>(source.keySet());
        keys.addAll(target.keySet());
        for (String key : keys) {
            Object oldValue = source.get(key);
            Object newValue = target.get(key);
            if (Objects.equals(oldValue, newValue)) {
                continue;
            }
            Map<String, Object> change = new LinkedHashMap<>();
            change.put("field", key);
            boolean sensitive = sensitiveFields != null && sensitiveFields.contains(key);
            change.put("before", sensitive ? changedMark(oldValue) : oldValue);
            change.put("after", sensitive ? changedMark(newValue) : newValue);
            changes.add(change);
        }
        try {
            return MAPPER.writeValueAsString(changes);
        } catch (Exception e) {
            throw new IllegalStateException("审计差异序列化失败", e);
        }
    }

    private static String changedMark(Object value) {
        return value == null ? "null->***" : REDACTED;
    }
}
