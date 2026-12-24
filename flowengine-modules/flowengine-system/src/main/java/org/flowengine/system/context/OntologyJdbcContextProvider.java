package org.flowengine.system.context;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/** 基于 ObjectType Manifest 的通用 ContextProvider：只读取已声明属性，SQL 标识符白名单校验。 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OntologyJdbcContextProvider implements ContextProvider {

    private static final Pattern IDENT = Pattern.compile("^[a-zA-Z_][a-zA-Z0-9_]*$");
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final Map<String, Map<String, Object>> manifests = new ConcurrentHashMap<>();
    private long loadedAt = 0L;

    @Override
    public String objectType() {
        return "*";
    }

    @Override
    public Map<String, Object> load(String objectType, Long objectId, String tenantId) {
        Map<String, Object> def = manifest(objectType);
        if (def == null || objectId == null) {
            return null;
        }
        String table = ident(String.valueOf(def.get("table")));
        String pk = ident(snake(String.valueOf(def.getOrDefault("primary_key", "id"))));
        if (table == null || pk == null) {
            return null;
        }
        boolean scoped = Boolean.TRUE.equals(def.get("tenant_scoped"));
        String sql = "SELECT * FROM " + table + " WHERE " + pk + " = ?" + (scoped ? " AND tenant_id = ?" : "") + " LIMIT 1";
        try {
            List<Map<String, Object>> rows = scoped
                ? jdbcTemplate.queryForList(sql, objectId, tenantId)
                : jdbcTemplate.queryForList(sql, objectId);
            if (rows.isEmpty()) {
                return null;
            }
            Map<String, Object> raw = rows.get(0);
            Map<String, Object> out = new LinkedHashMap<>();
            Object props = def.get("properties");
            if (props instanceof List<?> list) {
                for (Object p : list) {
                    if (!(p instanceof Map<?, ?> pm)) continue;
                    String name = String.valueOf(pm.get("name"));
                    Object value = raw.get(snake(name));
                    if (value == null) value = raw.get(name);
                    if (value != null) out.put(name, value);
                }
            }
            return out;
        } catch (Exception e) {
            log.debug("context provider query failed for {}: {}", objectType, e.getMessage());
            return null;
        }
    }

    public Map<String, Object> manifest(String objectType) {
        long now = System.currentTimeMillis();
        if (now - loadedAt > 60_000L || manifests.isEmpty()) {
            reload();
            loadedAt = now;
        }
        return manifests.get(objectType);
    }

    private void reload() {
        for (Path dir : List.of(Path.of("spec/ontology"), Path.of("../spec/ontology"))) {
            if (!Files.isDirectory(dir)) continue;
            try (var paths = Files.list(dir)) {
                paths.filter(p -> p.toString().endsWith(".json")).forEach(p -> {
                    try {
                        Map<String, Object> data = objectMapper.readValue(p.toFile(),
                            new TypeReference<LinkedHashMap<String, Object>>() {});
                        Object type = data.get("object_type");
                        if (type != null) manifests.put(String.valueOf(type), data);
                    } catch (Exception ignored) {
                        // malformed manifest is reported by spec-lint
                    }
                });
                if (!manifests.isEmpty()) return;
            } catch (Exception e) {
                log.debug("load ontology manifests failed: {}", e.getMessage());
            }
        }
    }

    private String ident(String s) {
        return s != null && IDENT.matcher(s).matches() ? s : null;
    }

    private String snake(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isUpperCase(c)) {
                if (i > 0) sb.append('_');
                sb.append(Character.toLowerCase(c));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}