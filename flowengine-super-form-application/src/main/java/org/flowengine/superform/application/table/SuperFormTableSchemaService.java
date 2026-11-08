package org.flowengine.superform.application.table;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.avue.application.AvueConfigApplicationService;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 超级表格物理表管理
 * <p>
 * 超级表格的行数据不写入任何现有表：每个绑定的 avue 表格在超级表单域内拥有专属物理表
 * fe_sf_tbl_&lt;configId&gt;，本服务负责把 avue 配置的列结构解析成列定义快照，
 * 并幂等地把这张物理表建出来。
 * <p>
 * 依赖说明：avue 的列结构存在 avue_config.option_json 里，本服务在**建表那一刻**读一次
 * 并固化快照，之后读写行数据不再依赖 avue 运行时。
 *
 * 20261108-chenweihua：新增超级表格物理表管理。
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class SuperFormTableSchemaService {

    /** 超级表格专属物理表名前缀 */
    private static final String TABLE_PREFIX = "fe_sf_tbl_";

    /** 合法列名：字母或下划线开头，后跟字母数字下划线，长度 ≤ 50 */
    private static final Pattern COLUMN_NAME_PATTERN = Pattern.compile("^[a-zA-Z_][a-zA-Z0-9_]{0,49}$");

    /** 物理列名在库内的最大长度（PG 标识符上限 63，留余量） */
    private static final int MAX_TABLE_NAME_LENGTH = 60;

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final AvueConfigApplicationService avueConfigApplicationService;

    /**
     * 物理表名：由 configId（雪花数字）拼出，无注入面。
     * 超长时截断并追加 4 位哈希，避免不同 configId 截断后撞名。
     */
    public String tableNameOf(Long configId) {
        String base = TABLE_PREFIX + configId;
        if (base.length() <= MAX_TABLE_NAME_LENGTH) {
            return base;
        }
        int keep = MAX_TABLE_NAME_LENGTH - 5;
        String hash = Integer.toHexString(configId.hashCode());
        return base.substring(0, keep) + "_" + hash;
    }

    /**
     * 从 avue 配置解析列定义快照。
     * <p>
     * 只取有 prop 的列；prop 非法（不满足列名白名单）时直接跳过而不是报错——
     * 一个坏列不该让整张表格建不出来。
     */
    public List<ColumnDef> resolveColumns(Long configId) {
        String optionJson = avueConfigApplicationService.selectById(configId).getOptionJson();
        if (StringUtils.isBlank(optionJson)) {
            throw new ServiceException("表格配置不存在或未保存列结构：" + configId);
        }
        List<Map<String, Object>> columns;
        try {
            columns = parseColumnList(optionJson);
        } catch (Exception e) {
            throw new ServiceException("表格列结构解析失败：" + e.getMessage());
        }
        if (columns == null || columns.isEmpty()) {
            throw new ServiceException("表格配置未定义任何列：" + configId);
        }
        List<ColumnDef> defs = new ArrayList<>();
        for (Map<String, Object> column : columns) {
            if (column == null) {
                continue;
            }
            String prop = str(column.get("prop"));
            if (StringUtils.isBlank(prop) || !COLUMN_NAME_PATTERN.matcher(prop).matches()) {
                continue;
            }
            String type = str(column.get("type"));
            defs.add(new ColumnDef(prop, str(column.get("label")), type, toDbType(type)));
        }
        if (defs.isEmpty()) {
            throw new ServiceException("表格配置的列名均不合法，无法建表：" + configId);
        }
        return defs;
    }

    /**
     * 取出 avue option_json 里的列数组。
     * <p>
     * avue 的 option_json 是个对象，列数组挂在 {@code column} 节点下（与 avue 域
     * FormulaConfigService 的解析口径一致）；历史上也存在直接存列数组的写法，
     * 两种都兼容，避免老配置建不出表。
     */
    private List<Map<String, Object>> parseColumnList(String optionJson) throws Exception {
        com.fasterxml.jackson.databind.JsonNode root = objectMapper.readTree(optionJson);
        if (root == null || root.isNull()) {
            return List.of();
        }
        if (root.isArray()) {
            return objectMapper.convertValue(root, new TypeReference<List<Map<String, Object>>>() {
            });
        }
        com.fasterxml.jackson.databind.JsonNode columnNode = root.get("column");
        if (columnNode == null || !columnNode.isArray()) {
            return List.of();
        }
        return objectMapper.convertValue(columnNode, new TypeReference<List<Map<String, Object>>>() {
        });
    }

    /** 列定义快照序列化为 JSON（存 super_form_table_def.column_json） */
    public String writeColumns(List<ColumnDef> defs) {
        try {
            return objectMapper.writeValueAsString(defs);
        } catch (Exception e) {
            throw new ServiceException("列定义序列化失败：" + e.getMessage());
        }
    }

    /** 列定义快照反序列化 */
    public List<ColumnDef> readColumns(String columnJson) {
        if (StringUtils.isBlank(columnJson)) {
            return List.of();
        }
        try {
            return objectMapper.readValue(columnJson, new TypeReference<List<ColumnDef>>() {
            });
        } catch (Exception e) {
            log.warn("[SuperFormTableSchema] 列定义快照解析失败，按空处理: {}", columnJson);
            return List.of();
        }
    }

    /**
     * 幂等创建超级表格的专属物理表。
     * <p>
     * 之所以用 JDBC 而不是 MyBatis-Plus：这是运行期动态 DDL，表名与列名在调用时才确定，
     * MP 的实体映射无法承载。列名来自列定义快照且已过白名单校验。
     */
    public void ensureTable(String tableName, List<ColumnDef> defs) {
        StringBuilder sql = new StringBuilder();
        sql.append("CREATE TABLE IF NOT EXISTS ").append(quoteIdent(tableName)).append(" (")
           .append("id BIGINT NOT NULL, ")
           .append("instance_id BIGINT NOT NULL");
        for (ColumnDef def : defs) {
            sql.append(", ").append(quoteIdent(def.prop())).append(' ').append(def.dbType());
        }
        sql.append(", create_by VARCHAR(64) DEFAULT '', ")
           .append("create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP, ")
           .append("update_by VARCHAR(64) DEFAULT '', ")
           .append("update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP, ")
           .append("del_flag SMALLINT NOT NULL DEFAULT 0, ")
           .append("tenant_id VARCHAR(20) NOT NULL DEFAULT '000000', ")
           .append("CONSTRAINT ").append(quoteIdent("pk_" + tableName)).append(" PRIMARY KEY (id))");
        jdbcTemplate.execute(sql.toString());

        // 实例维度索引：tab 列表查询走这个索引前缀，不做全表扫
        jdbcTemplate.execute("CREATE INDEX IF NOT EXISTS "
                              + quoteIdent("idx_" + tableName + "_inst")
                              + " ON " + quoteIdent(tableName) + " (instance_id, id) WHERE del_flag = 0");
        // 按创建时间排序的列表
        jdbcTemplate.execute("CREATE INDEX IF NOT EXISTS "
                              + quoteIdent("idx_" + tableName + "_inst_time")
                              + " ON " + quoteIdent(tableName) + " (instance_id, create_time DESC) WHERE del_flag = 0");
    }

    /** 标识符加双引号（大小写敏感且防注入） */
    public static String quoteIdent(String ident) {
        return '"' + ident.replace("\"", "\"\"") + '"';
    }

    /**
     * avue 列类型 → PG 列类型。
     * <p>
     * 认不出的类型统一落 VARCHAR(255)：宁可存不下时前端报错，也不要因为一个陌生类型
     * 让整张表建不出来。
     */
    private String toDbType(String avueType) {
        String type = avueType == null ? "" : avueType.trim().toLowerCase(Locale.ROOT);
        return switch (type) {
            case "number" -> "NUMERIC(20,6)";
            case "textarea", "editor" -> "TEXT";
            case "date" -> "DATE";
            case "datetime" -> "TIMESTAMP";
            case "dynamic", "json" -> "JSONB";
            case "switch", "checkbox", "radio", "select", "cascader", "tree", "rate" -> "VARCHAR(255)";
            default -> "VARCHAR(255)";
        };
    }

    private String str(Object value) {
        return value == null ? null : value.toString();
    }

    /**
     * 列定义
     *
     * @param prop   字段名（同时是物理列名）
     * @param label  显示名
     * @param type   avue 列类型（前端渲染用）
     * @param dbType PG 列类型
     */
    public record ColumnDef(String prop, String label, String type, String dbType) {
    }
}
