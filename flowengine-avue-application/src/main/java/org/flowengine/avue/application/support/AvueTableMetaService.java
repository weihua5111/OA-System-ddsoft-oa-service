package org.flowengine.avue.application.support;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.RequiredArgsConstructor;
import org.flowengine.form.application.formdata.FormTableManagerService;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldMetaPO;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 20261003-chenweihua：物理表元信息解析（字段白名单的唯一来源）
 * <p>
 * 数据执行器拼 SQL 时只能信任 fe_frm_field_meta 里登记过的列名，所以这里把
 * "formKey + version → 物理表 + 字段列表"收敛成一处，避免每个调用点各查一遍、
 * 各自定义一套白名单。
 * <p>
 * 缓存策略：表名与字段元数据由 DDL 引擎自己缓存（FormTableManagerService 内部 ConcurrentHashMap），
 * 这里只额外缓存"formKey → 最新版本"，因为绑定里通常不写死版本，每次都查库会多一条 SQL。
 */
@Service
@RequiredArgsConstructor
public class AvueTableMetaService {

    private final FormTableManagerService tableManager;
    private final JdbcTemplate jdbcTemplate;

    /** formKey → 最新已建表版本；5 分钟过期，保证新建表后最多 5 分钟即可见 */
    private final Cache<String, Integer> latestVersionCache = Caffeine.newBuilder()
            .expireAfterWrite(5, TimeUnit.MINUTES)
            .maximumSize(2_000)
            .build();

    /**
     * 解析物理表元信息
     *
     * @param formKey      表单 key（fd_x）
     * @param formVersion  版本，为空取最新
     * @return 元信息；表单尚未建表时返回 null（调用方按"未发布"处理）
     */
    public TableMeta resolve(String formKey, Integer formVersion) {
        if (formKey == null || formKey.isBlank()) {
            return null;
        }
        int version = formVersion != null && formVersion > 0 ? formVersion : latestVersion(formKey);
        if (version <= 0) {
            return null;
        }
        String tableName = tableManager.getTableName(formKey, version);
        if (tableName == null) {
            return null;
        }
        List<FrmFieldMetaPO> fields = tableManager.getFieldMetas(tableName);
        return new TableMeta(tableName, formKey, version, fields);
    }

    /**
     * 查该表单已建表的最新版本（DDL 引擎每次发布都可能升版，取最大版本即当前生效版本）
     */
    private int latestVersion(String formKey) {
        Integer cached = latestVersionCache.getIfPresent(formKey);
        if (cached != null) {
            return cached;
        }
        List<Integer> versions = jdbcTemplate.queryForList(
                "SELECT form_version FROM fe_frm_physical_table WHERE form_key = ? ORDER BY form_version DESC LIMIT 1",
                Integer.class, formKey);
        int version = versions.isEmpty() ? 0 : versions.get(0);
        if (version > 0) {
            latestVersionCache.put(formKey, version);
        }
        return version;
    }

    /**
     * 物理表元信息快照
     */
    public static class TableMeta {

        private final String tableName;
        private final String formKey;
        private final int formVersion;
        private final List<FrmFieldMetaPO> fields;
        /** 物理列名 → 字段元数据 */
        private final Map<String, FrmFieldMetaPO> byColumn;
        /** 表单字段名 → 字段元数据 */
        private final Map<String, FrmFieldMetaPO> byField;

        public TableMeta(String tableName, String formKey, int formVersion, List<FrmFieldMetaPO> fields) {
            this.tableName = tableName;
            this.formKey = formKey;
            this.formVersion = formVersion;
            this.fields = fields == null ? List.of() : fields;
            this.byColumn = new LinkedHashMap<>();
            this.byField = new LinkedHashMap<>();
            for (FrmFieldMetaPO meta : this.fields) {
                if (meta.getDbColumn() != null) {
                    this.byColumn.put(meta.getDbColumn(), meta);
                }
                if (meta.getFieldName() != null) {
                    this.byField.put(meta.getFieldName(), meta);
                }
            }
        }

        public String getTableName() {
            return tableName;
        }

        public String getFormKey() {
            return formKey;
        }

        public int getFormVersion() {
            return formVersion;
        }

        public List<FrmFieldMetaPO> getFields() {
            return fields;
        }

        /**
         * 按物理列名取字段元数据，未登记返回 null（即不允许出现在 SQL 中）
         */
        public FrmFieldMetaPO getByColumn(String column) {
            return column == null ? null : byColumn.get(column);
        }

        public FrmFieldMetaPO getByField(String fieldName) {
            return fieldName == null ? null : byField.get(fieldName);
        }
    }
}
