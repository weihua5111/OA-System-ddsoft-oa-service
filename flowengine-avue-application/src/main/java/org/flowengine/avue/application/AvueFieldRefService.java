package org.flowengine.avue.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.avue.application.support.AvueTableMetaService;
import org.flowengine.avue.domain.model.entity.AvueFieldRef;
import org.flowengine.avue.domain.repository.AvueFieldRefRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.form.application.formdata.FormTableManagerService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 20261003-chenweihua：列数据引用（某列的可选值从哪来）
 * <p>
 * 安全约束：ref_config 只允许结构化字段映射（source/labelField/valueField/filterField），
 * 一旦放开自由 SQL 片段，等于把任意查询能力交给前端配置，因此这里的表名与列名
 * 全部走 fe_frm_physical_table / fe_frm_field_meta 白名单校验，值一律参数绑定。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AvueFieldRefService {

    private static final int MAX_OPTIONS = 500;

    private final AvueFieldRefRepository refRepository;
    private final AvueTableMetaService tableMetaService;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    /** 选项变化频率低，按 (configId, 字段) 缓存 5 分钟，避免每次开下拉都查库 */
    private final Cache<String, List<Map<String, Object>>> optionCache = Caffeine.newBuilder()
            .expireAfterWrite(5, TimeUnit.MINUTES)
            .maximumSize(2_000)
            .build();

    /**
     * 取某列的可选值（固定过滤，走缓存）
     *
     * @return [{label, value}]
     */
    public List<Map<String, Object>> options(String configId, String fieldProp) {
        return options(configId, fieldProp, null);
    }

    /**
     * 取某列的可选值
     *
     * @param rowValue 当前行过滤值：级联列（ref_config.filterFromRow）用它做过滤条件；
     *                 固定过滤走缓存，级联结果随行变化，一律绕过缓存实时查库
     * @return [{label, value}]
     */
    public List<Map<String, Object>> options(String configId, String fieldProp, String rowValue) {
        boolean rowFiltered = rowValue != null && !rowValue.isBlank();
        String cacheKey = configId + "#" + fieldProp;
        if (!rowFiltered) {
            List<Map<String, Object>> cached = optionCache.getIfPresent(cacheKey);
            if (cached != null) {
                return cached;
            }
        }
        AvueFieldRef ref = refRepository.selectByConfigAndField(configId, fieldProp);
        List<Map<String, Object>> options = ref == null ? List.of() : resolve(ref, rowValue);
        if (!rowFiltered) {
            optionCache.put(cacheKey, options);
        }
        return options;
    }

    private List<Map<String, Object>> resolve(AvueFieldRef ref, String rowValue) {
        JsonNode config = parseConfig(ref.getRefConfig());
        if (config == null) {
            return List.of();
        }
        return switch (ref.getRefType()) {
            case "dict" -> fromDict(text(config, "source"));
            case "table", "form" -> fromTable(config, rowValue);
            default -> List.of();
        };
    }

    /**
     * 字典：dict_type 是枚举值，走参数绑定，不接受任何 SQL 片段
     */
    private List<Map<String, Object>> fromDict(String dictType) {
        if (dictType == null || dictType.isBlank()) {
            return List.of();
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT dict_label, dict_value FROM sys_dict_data WHERE dict_type = ? ORDER BY dict_sort",
                dictType);
        return toOptions(rows, "dict_label", "dict_value");
    }

    /**
     * 物理表：source 必须是已登记的动态物理表，列必须是该表登记过的业务列。
     * <p>
     * 过滤有两种互斥模式：
     * ①固定过滤（filterField + filterValue）：G2 既有行为，值写死在配置里；
     * ②级联（filterField + filterFromRow）：过滤值取自当前行字段（rowValue），
     * 父字段未选时无可选项，不查库；结果随行变化，由调用方保证不入缓存。
     */
    private List<Map<String, Object>> fromTable(JsonNode config, String rowValue) {
        String source = text(config, "source");
        String labelField = text(config, "labelField");
        String valueField = text(config, "valueField");
        if (source == null || labelField == null || valueField == null) {
            return List.of();
        }
        AvueTableMetaService.TableMeta meta = resolveMeta(source, config);
        if (meta == null) {
            return List.of();
        }
        String labelColumn = columnOf(meta, labelField);
        String valueColumn = columnOf(meta, valueField);
        if (labelColumn == null || valueColumn == null) {
            log.warn("[AvueFieldRef] 引用列不在白名单内: source={}, label={}, value={}", source, labelField, valueField);
            return List.of();
        }
        StringBuilder sql = new StringBuilder("SELECT ")
                .append(FormTableManagerService.quoteIdent(labelColumn)).append(" AS label, ")
                .append(FormTableManagerService.quoteIdent(valueColumn)).append(" AS value FROM ")
                .append(FormTableManagerService.quoteIdent(meta.getTableName()))
                .append(" WHERE del_flag = 0");
        List<Object> args = new ArrayList<>();
        String filterField = text(config, "filterField");
        String filterFromRow = text(config, "filterFromRow");
        boolean rowFiltered = filterFromRow != null && !filterFromRow.isBlank();
        if (rowFiltered) {
            // 级联：父字段未选中时子列无可选项，直接返回，避免全量下拉
            if (rowValue == null || rowValue.isBlank()) {
                return List.of();
            }
            String filterColumn = columnOf(meta, filterField);
            if (filterColumn == null) {
                log.warn("[AvueFieldRef] 级联过滤列不在白名单内: {}", filterField);
                return List.of();
            }
            sql.append(" AND ").append(FormTableManagerService.quoteIdent(filterColumn)).append(" = ?");
            args.add(rowValue);
        } else {
            String filterValue = text(config, "filterValue");
            if (filterField != null && filterValue != null) {
                String filterColumn = columnOf(meta, filterField);
                if (filterColumn == null) {
                    log.warn("[AvueFieldRef] 过滤列不在白名单内: {}", filterField);
                    return List.of();
                }
                sql.append(" AND ").append(FormTableManagerService.quoteIdent(filterColumn)).append(" = ?");
                args.add(filterValue);
            }
        }
        sql.append(" ORDER BY ").append(FormTableManagerService.quoteIdent(valueColumn)).append(" LIMIT ").append(MAX_OPTIONS);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql.toString(), args.toArray());
        return toOptions(rows, "label", "value");
    }

    /**
     * source 可能是 formKey（fd_x）也可能是物理表名，两者都要能解析且必须已登记
     */
    private AvueTableMetaService.TableMeta resolveMeta(String source, JsonNode config) {
        AvueTableMetaService.TableMeta byKey = tableMetaService.resolve(source, null);
        if (byKey != null) {
            return byKey;
        }
        Integer version = config.has("formVersion") ? config.get("formVersion").asInt() : null;
        String formKey = text(config, "formKey");
        if (formKey != null) {
            return tableMetaService.resolve(formKey, version);
        }
        // 直接传物理表名的情况：必须能在登记表里找到，防止任意表访问
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM fe_frm_physical_table WHERE table_name = ?", Integer.class, source);
        if (count == null || count == 0) {
            log.warn("[AvueFieldRef] 引用来源未登记，拒绝访问: {}", source);
            return null;
        }
        String key = jdbcTemplate.queryForObject(
                "SELECT form_key FROM fe_frm_physical_table WHERE table_name = ? LIMIT 1", String.class, source);
        return tableMetaService.resolve(key, version);
    }

    private String columnOf(AvueTableMetaService.TableMeta meta, String field) {
        var meta1 = meta.getByField(field);
        if (meta1 != null) {
            return meta1.getDbColumn();
        }
        var byColumn = meta.getByColumn(field);
        return byColumn == null ? null : byColumn.getDbColumn();
    }

    private List<Map<String, Object>> toOptions(List<Map<String, Object>> rows, String labelKey, String valueKey) {
        List<Map<String, Object>> options = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            Object value = row.get(valueKey);
            Object label = row.get(labelKey);
            if (value == null) {
                continue;
            }
            Map<String, Object> option = new LinkedHashMap<>(2);
            option.put("value", value instanceof Number ? value.toString() : value);
            option.put("label", label == null ? value.toString() : label.toString());
            options.add(option);
        }
        return options;
    }

    private JsonNode parseConfig(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readTree(json);
        } catch (Exception e) {
            throw new ServiceException("引用配置解析失败");
        }
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }
}
