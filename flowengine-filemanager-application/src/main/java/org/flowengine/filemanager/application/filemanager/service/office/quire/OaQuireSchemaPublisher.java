package org.flowengine.filemanager.application.filemanager.service.office.quire;

import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.office.MiniOfficeService;
import org.flowengine.form.application.formdata.FormSchema;
import org.flowengine.form.application.formdata.FormTableManagerService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 20261111-chenweihua：表单结构发布（B 线 T0-11，契约 §4.4.3 / §4.6.3）。
 *
 * <p>职责：解析 docx 组件 → 交给 {@link FormTableManagerService} 建宽表/增量加列 →
 * 重建三列明细视图 → 写 {@code oa_quire_doc} 登记。</p>
 *
 * <p><b>为什么自己不建表</b>：物理表要同时被表单模式、流程数据源、报表使用，
 * 列命名（f_ 前缀）、元数据（fe_frm_field_meta）、UNIQUE(inst_id, step_id)、审计列口径
 * 都已在 FormTableManagerService 收口，重写一套必然漂移。</p>
 *
 * <p><b>事务边界</b>：本方法<b>不能</b>包 @Transactional —— {@code ensurePhysicalTable}
 * 内部持会话级 advisory lock 串行化建表，包进事务会让锁一直持到事务结束；
 * 登记表的写入是「单条 UPDATE，未命中再 INSERT」，本身原子。</p>
 *
 * <p><b>幂等</b>：schema_hash（组件 id+type 排序后 MD5）未变且物理表存在时跳过 DDL；
 * 视图每次发布都重建（组件改中文名不在 hash 里，但视图里的 label 要跟着变）。</p>
 */
@Slf4j
@Service
public class OaQuireSchemaPublisher {

    /** 表单 key 前缀：一份文档一张表，版本固定 1（重发布靠增量加列，不建新表） */
    private static final String FORM_KEY_PREFIX = "oaq_";
    private static final int FORM_VERSION = 1;
    /** 物理宽表名：fe_frm_oaq_<fileId>_v1（与 FormTableManagerService 的命名规则一致） */
    private static final String TABLE_PREFIX = "fe_frm_oaq_";
    /** 三列明细视图名 */
    private static final String VIEW_PREFIX = "v_oaq_";
    /** 建表触发来源，写进 fe_frm_physical_table.trigger_source，便于区分表单设计器与文档发布 */
    private static final String TRIGGER_SOURCE = "oa-quire";

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final OaQuireDocxParser parser;
    private final MiniOfficeService miniOfficeService;
    private final FormTableManagerService formTableManagerService;
    private final JdbcTemplate jdbcTemplate;

    public OaQuireSchemaPublisher(OaQuireDocxParser parser,
                                  MiniOfficeService miniOfficeService,
                                  FormTableManagerService formTableManagerService,
                                  JdbcTemplate jdbcTemplate) {
        this.parser = parser;
        this.miniOfficeService = miniOfficeService;
        this.formTableManagerService = formTableManagerService;
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 发布（幂等）：解析标签 → 建表/加列 → 重建视图 → 登记。
     *
     * @return 契约 §5.3 响应体：tableName/viewName/columnCount/addedColumns/skipped
     */
    public Map<String, Object> publish(Long fileId, String userId) {
        if (!miniOfficeService.hasEditPermission(fileId, userId)) {
            throw new ServiceException("没有编辑该文件的权限", 403);
        }
        Map<String, Object> document = miniOfficeService.readDocument(fileId, userId);
        byte[] content = (byte[]) document.get("content");
        String fileName = String.valueOf(document.get("fileName"));
        List<OaQuireDocxParser.Component> components = parser.parse(content).components();

        String schemaHash = schemaHash(components);
        Map<String, Object> stored = findDoc(fileId);
        String storedHash = stored == null ? null : (String) stored.get("schema_hash");
        String tableName = tableName(fileId);
        String viewName = viewName(fileId);

        boolean exists = tableExists(tableName);
        boolean skipped = exists && schemaHash.equals(storedHash);
        // 必须在 DDL 之前取列快照，否则「建表后再查」前后必然相同，永远算不出新增列
        Map<String, ColumnInfo> columnsBefore = exists ? columnInfo(tableName) : Map.of();

        if (!skipped) {
            // 组件类型变了但物理列还在：跨类型不自动 ALTER（视图依赖 + 历史数据可能转不过去），
            // 提前拒绝比保存时抛 22001/42804 更可控
            assertTypeCompatible(fileId, components, columnsBefore);
            try {
                formTableManagerService.ensurePhysicalTable(buildSchema(fileId, fileName, components), TRIGGER_SOURCE);
            } catch (ServiceException e) {
                throw e;
            } catch (Exception e) {
                log.error("[OaQuirePublish] 建表失败: fileId={}, err={}", fileId, e.getMessage(), e);
                throw new ServiceException("表单结构发布失败", 500);
            }
        }

        List<String> addedColumns = new ArrayList<>();
        if (!skipped) {
            for (String column : businessColumns(tableName)) {
                if (!columnsBefore.containsKey(column)) {
                    addedColumns.add(column);
                }
            }
        }

        try {
            jdbcTemplate.execute(buildViewSql(viewName, tableName, components));
        } catch (Exception e) {
            log.error("[OaQuirePublish] 重建视图失败: fileId={}, view={}, err={}", fileId, viewName, e.getMessage(), e);
            throw new ServiceException("表单结构发布失败", 500);
        }

        upsertDoc(fileId, components, schemaHash, tableName, viewName, userId);
        log.info("[OaQuirePublish] 发布完成: fileId={}, components={}, table={}, view={}, skipped={}, added={}",
                fileId, components.size(), tableName, viewName, skipped, addedColumns.size());

        return Map.of(
                "tableName", tableName,
                "viewName", viewName,
                "columnCount", components.size(),
                "addedColumns", addedColumns,
                "skipped", skipped);
    }

    /** 已发布登记（不存在返回 null）；密码相关列一并取出，供 meta/hasPassword 判断 */
    public Map<String, Object> findDoc(Long fileId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT file_id, form_key, table_name, view_name, column_json, schema_hash, "
                        + "pwd_hash, pwd_salt, pwd_iter, status "
                        + "FROM oa_quire_doc WHERE file_id = ? AND del_flag = '0'",
                fileId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 物理宽表是否已建（password 可在发布前设置，不能用登记行是否存在判断「已发布」） */
    public boolean tableExists(String tableName) {
        return relationExists(tableName);
    }

    /** 三列视图是否存在（读值时用来区分「未发布」与「查询失败」） */
    public boolean viewExists(String viewName) {
        return relationExists(viewName);
    }

    /**
     * 关系（表/视图）是否存在。
     *
     * <p>用 {@code to_regclass} 而不是 information_schema：前者直接走 pg_class 索引，
     * 后者是带权限过滤的系统视图，每次都要展开几十个 catalog 表；本方法在每次保存/读值时都会调用。</p>
     */
    private boolean relationExists(String name) {
        if (name == null || name.isBlank()) {
            return false;
        }
        Boolean exists = jdbcTemplate.queryForObject("SELECT to_regclass(?) IS NOT NULL", Boolean.class, name);
        return Boolean.TRUE.equals(exists);
    }

    /**
     * 保存密码哈希。文档可能尚未发布，此时也要能存密码，
     * 因此表名/视图名直接写「发布后会用的名字」（由 fileId 决定，不依赖 DDL 是否执行）。
     */
    public void savePassword(Long fileId, String pwdHash, String pwdSalt, int iterations, String userId) {
        int updated = jdbcTemplate.update(
                "UPDATE oa_quire_doc SET pwd_hash = ?, pwd_salt = ?, pwd_iter = ?, update_by = ?, "
                        + "update_time = CURRENT_TIMESTAMP WHERE file_id = ? AND del_flag = '0'",
                pwdHash, pwdSalt, iterations, userIdAsLong(userId), fileId);
        if (updated > 0) {
            return;
        }
        try {
            jdbcTemplate.update(
                    "INSERT INTO oa_quire_doc (id, file_id, form_key, table_name, view_name, pwd_hash, pwd_salt, "
                            + "pwd_iter, status, create_by, create_time, update_by, update_time, del_flag, tenant_id) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'ACTIVE', ?, CURRENT_TIMESTAMP, ?, CURRENT_TIMESTAMP, '0', ?)",
                    IdUtil.getSnowflakeNextId(), fileId, formKey(fileId), tableName(fileId), viewName(fileId),
                    pwdHash, pwdSalt, iterations, userIdAsLong(userId), userIdAsLong(userId), tenantId());
        } catch (DuplicateKeyException e) {
            // 并发首次设置密码：UPDATE 都没命中后同时 INSERT，后到的撞部分唯一索引，改回更新即可
            log.warn("[OaQuirePublish] 密码登记并发插入，改为更新: fileId={}", fileId);
            jdbcTemplate.update(
                    "UPDATE oa_quire_doc SET pwd_hash = ?, pwd_salt = ?, pwd_iter = ?, update_by = ?, "
                            + "update_time = CURRENT_TIMESTAMP WHERE file_id = ? AND del_flag = '0'",
                    pwdHash, pwdSalt, iterations, userIdAsLong(userId), fileId);
        }
    }

    // ==================== 命名与 schema ====================

    static String formKey(Long fileId) {
        return FORM_KEY_PREFIX + fileId;
    }

    static String tableName(Long fileId) {
        return TABLE_PREFIX + fileId + "_v1";
    }

    static String viewName(Long fileId) {
        return VIEW_PREFIX + fileId;
    }

    /** 组件 → 表单域 schema；字段名就是组件 ID，物理列由执行器加 f_ 前缀 */
    private static FormSchema buildSchema(Long fileId, String fileName, List<OaQuireDocxParser.Component> components) {
        FormSchema schema = new FormSchema();
        schema.setFormKey(formKey(fileId));
        schema.setFormVersion(FORM_VERSION);
        schema.setFormName(fileName);
        List<FormSchema.FieldSchema> fields = new ArrayList<>(components.size());
        int ordinal = 0;
        for (OaQuireDocxParser.Component c : components) {
            FormSchema.FieldSchema field = new FormSchema.FieldSchema();
            field.setFieldName(c.getComponentId());
            field.setTitle(c.getLabel());
            field.setWidgetType(OaQuireValueCodec.widgetType(c.getType()));
            field.setDbType(OaQuireValueCodec.dbType(c.getType()));
            field.setDbLength(OaQuireValueCodec.dbLength(c.getType()));
            field.setNullable(1);
            field.setOrdinal(ordinal++);
            fields.add(field);
        }
        schema.setFields(fields);
        return schema;
    }

    /** 组件 id+type 的 MD5：只有字段集合变化才触发 DDL，改中文名不重建表 */
    private static String schemaHash(List<OaQuireDocxParser.Component> components) {
        List<String> pairs = new ArrayList<>(components.size());
        for (OaQuireDocxParser.Component c : components) {
            pairs.add(c.getComponentId() + ":" + c.getType());
        }
        pairs.sort(String::compareTo);
        return DigestUtil.md5Hex(String.join("|", pairs).getBytes(StandardCharsets.UTF_8));
    }

    /** 物理表里的业务列（f_ 前缀，f_ext 兜底列不算业务字段） */
    private Set<String> businessColumns(String tableName) {
        return columnInfo(tableName).keySet();
    }

    /** 业务列的类型信息；发布时同时用于「新增列」差集与「类型变更」兼容校验 */
    private Map<String, ColumnInfo> columnInfo(String tableName) {
        Map<String, ColumnInfo> result = new LinkedHashMap<>();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT column_name, data_type, character_maximum_length FROM information_schema.columns "
                        + "WHERE table_schema = 'public' AND table_name = ? ORDER BY ordinal_position",
                tableName);
        for (Map<String, Object> row : rows) {
            String column = String.valueOf(row.get("column_name"));
            if (!column.startsWith("f_") || "f_ext".equals(column)) {
                continue;
            }
            Object length = row.get("character_maximum_length");
            result.put(column, new ColumnInfo(String.valueOf(row.get("data_type")),
                    length instanceof Number n ? n.intValue() : null));
        }
        return result;
    }

    /**
     * 校验组件类型变更是否仍与已建物理列兼容。
     *
     * <p>规则：同族且长度不缩窄才允许（如 oaText→oaSelect 同是 VARCHAR(512)；
     * oaText→oaImage 会从 512 放宽到 1024，现有列装不下新值，也拒绝）。
     * 跨族（VARCHAR→DATE / SMALLINT→VARCHAR…）一律拒绝。</p>
     *
     * <p>为什么不自动 ALTER：列被三列视图依赖，PG 会拒绝改类型；先 DROP 视图再改，
     * 一旦历史数据转换失败，视图就处于丢失状态。让设计者删掉原控件再插入新控件
     * （新 componentId → 新列，旧列与历史值保留可查）是当前代价最小且不丢数据的做法。</p>
     */
    private void assertTypeCompatible(Long fileId, List<OaQuireDocxParser.Component> components,
                                      Map<String, ColumnInfo> columns) {
        for (OaQuireDocxParser.Component component : components) {
            String column = OaQuireValueCodec.columnName(component.getComponentId());
            ColumnInfo actual = columns.get(column);
            if (actual == null) {
                continue; // 新组件，建列时按新类型创建
            }
            String desiredDbType = OaQuireValueCodec.dbType(component.getType());
            Integer desiredLength = OaQuireValueCodec.dbLength(component.getType());
            boolean compatible = switch (desiredDbType) {
                case "VARCHAR" -> "character varying".equals(actual.dataType())
                        && (desiredLength == null || actual.length() == null || actual.length() >= desiredLength);
                case "TEXT" -> "text".equals(actual.dataType());
                case "SMALLINT" -> "smallint".equals(actual.dataType());
                case "DATE" -> "date".equals(actual.dataType());
                case "TIMESTAMP" -> actual.dataType() != null && actual.dataType().startsWith("timestamp");
                default -> false;
            };
            if (!compatible) {
                String actualLabel = actual.dataType() + (actual.length() == null ? "" : "(" + actual.length() + ")");
                String desiredLabel = desiredDbType + (desiredLength == null ? "" : "(" + desiredLength + ")");
                log.warn("[OaQuirePublish] 组件类型与物理列不兼容，拒绝发布: fileId={}, component={}, actual={}, desired={}",
                        fileId, component.getComponentId(), actualLabel, desiredLabel);
                throw new ServiceException("组件 " + component.getComponentId() + " 的类型变更会破坏已建物理列（"
                        + actualLabel + " → " + desiredLabel + "），请删除该组件后重新插入", 409);
            }
        }
    }

    /** information_schema.columns 的类型快照（只用于兼容校验与新增列差集） */
    private record ColumnInfo(String dataType, Integer length) {
    }

    // ==================== 视图 ====================

    /**
     * 三列明细视图（契约 §4.6.3）：宽表 unpivot 成
     * {@code inst_id / step_id / component_id / component_label / component_value / ordinal_ / create_time}。
     *
     * <p>用显式 UNION ALL 而不是 {@code jsonb_each_text(to_jsonb(t))}：后者的列名依赖
     * fe_frm_field_meta 与物理列精确匹配，存量元数据有脏数据时视图会查不到行；
     * 显式生成的列名、中文名都来自本次发布快照，完全确定。</p>
     *
     * <p>视图列固定 7 列，因此组件增减时可直接 CREATE OR REPLACE，不需要 DROP。</p>
     */
    private static String buildViewSql(String viewName, String tableName, List<OaQuireDocxParser.Component> components) {
        String quotedTable = quoteIdent(tableName);
        if (components.isEmpty()) {
            // 无组件时仍要建出列结构，让报表端 SQL 不必判空；WHERE false 保证不返回数据
            return "CREATE OR REPLACE VIEW " + quoteIdent(viewName) + " AS SELECT "
                    + "inst_id, step_id, NULL::text AS component_id, NULL::text AS component_label, "
                    + "NULL::text AS component_value, 0 AS ordinal_, create_time FROM " + quotedTable
                    + " WHERE false";
        }
        StringBuilder sql = new StringBuilder(256 + components.size() * 160);
        sql.append("CREATE OR REPLACE VIEW ").append(quoteIdent(viewName)).append(" AS ");
        int ordinal = 0;
        for (OaQuireDocxParser.Component c : components) {
            if (ordinal > 0) {
                sql.append(" UNION ALL ");
            }
            sql.append("SELECT inst_id, step_id, ")
                    .append(literal(c.getComponentId())).append("::text AS component_id, ")
                    .append(literal(sanitizeLabel(c.getLabel()))).append("::text AS component_label, ")
                    .append(quoteIdent(OaQuireValueCodec.columnName(c.getComponentId()))).append("::text AS component_value, ")
                    .append(ordinal).append(" AS ordinal_, create_time FROM ").append(quotedTable);
            ordinal++;
        }
        return sql.toString();
    }

    /** 中文名去掉换行/制表符：视图字面量里保留换行会让 SQL 难读且容易踩转义问题 */
    private static String sanitizeLabel(String label) {
        if (label == null || label.isBlank()) {
            return "未命名字段";
        }
        return label.replaceAll("[\\r\\n\\t]", " ").trim();
    }

    // ==================== 登记表 ====================

    /**
     * 写发布登记。
     *
     * <p>唯一索引是部分索引（WHERE del_flag='0'），ON CONFLICT 无法在不带谓词时命中，
     * 因此用「先 UPDATE，未命中再 INSERT」，两步都在自动提交下完成。</p>
     */
    private void upsertDoc(Long fileId, List<OaQuireDocxParser.Component> components, String schemaHash,
                           String tableName, String viewName, String userId) {
        List<Map<String, Object>> snapshot = new ArrayList<>(components.size());
        for (OaQuireDocxParser.Component c : components) {
            Map<String, Object> item = new LinkedHashMap<>(8);
            item.put("componentId", c.getComponentId());
            item.put("label", c.getLabel());
            item.put("type", c.getType());
            item.put("dbColumn", OaQuireValueCodec.columnName(c.getComponentId()));
            item.put("required", c.isRequired());
            snapshot.add(item);
        }
        String columnJson;
        try {
            columnJson = MAPPER.writeValueAsString(snapshot);
        } catch (Exception e) {
            // 自己构造的 Map 序列化不会失败；真失败说明 Jackson 环境异常，必须暴露
            throw new ServiceException("字段快照序列化失败: " + e.getMessage());
        }
        int updated = updateDoc(fileId, columnJson, schemaHash, tableName, viewName, userId);
        if (updated > 0) {
            return;
        }
        try {
            jdbcTemplate.update(
                    "INSERT INTO oa_quire_doc (id, file_id, form_key, table_name, view_name, column_json, schema_hash, "
                            + "status, create_by, create_time, update_by, update_time, del_flag, tenant_id) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, 'ACTIVE', ?, CURRENT_TIMESTAMP, ?, CURRENT_TIMESTAMP, '0', ?)",
                    IdUtil.getSnowflakeNextId(), fileId, formKey(fileId), tableName, viewName, columnJson, schemaHash,
                    userIdAsLong(userId), userIdAsLong(userId), tenantId());
        } catch (DuplicateKeyException e) {
            // 两个窗口同时首次发布：都 UPDATE 未命中后同时 INSERT，后到的撞部分唯一索引。
            // 这不是失败，重跑一次 UPDATE 覆盖先到者的 hash 即可。
            log.warn("[OaQuirePublish] 发布登记并发插入，改为更新: fileId={}", fileId);
            updateDoc(fileId, columnJson, schemaHash, tableName, viewName, userId);
        }
    }

    /** 更新发布登记，返回影响行数（0 = 尚未登记） */
    private int updateDoc(Long fileId, String columnJson, String schemaHash,
                          String tableName, String viewName, String userId) {
        return jdbcTemplate.update(
                "UPDATE oa_quire_doc SET form_key = ?, table_name = ?, view_name = ?, column_json = ?, "
                        + "schema_hash = ?, update_by = ?, update_time = CURRENT_TIMESTAMP "
                        + "WHERE file_id = ? AND del_flag = '0'",
                formKey(fileId), tableName, viewName, columnJson, schemaHash, userIdAsLong(userId), fileId);
    }

    /**
     * 登录用户 id 转 Long。{@code oa_quire_doc} 的 create_by / update_by 是 <b>bigint</b>，
     * 而 {@code LoginHelper.getUserIdStr()} 给的是 String；直接把 String 绑到 bigint 参数上，
     * pgjdbc 会按 varchar 发送，PostgreSQL 报
     * {@code column "update_by" is of type bigint but expression is of type text}，
     * 表现为发布/设密码 500 且登记行永远是空的（幂等判断也因此失效）。
     */
    private static Long userIdAsLong(String userId) {
        if (userId == null || userId.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(userId.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 当前租户：动态表默认值恒为 000000，这里显式写入登录租户，避免跨租户数据落错 */
    private static String tenantId() {
        String tenantId = LoginHelper.getTenantId();
        return tenantId == null || tenantId.isBlank() ? "000000" : tenantId;
    }

    // ==================== SQL 工具 ====================

    /** 标识符加引号：物理表/视图名由本类生成，不含特殊字符，但引号能保住大小写 */
    private static String quoteIdent(String ident) {
        return "\"" + ident.replace("\"", "\"\"") + "\"";
    }

    /** 字符串字面量：单引号转义，防组件名里带 ' 破坏视图 SQL */
    private static String literal(String value) {
        return "'" + value.replace("'", "''") + "'";
    }
}
