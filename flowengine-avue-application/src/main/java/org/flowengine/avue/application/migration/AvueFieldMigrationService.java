package org.flowengine.avue.application.migration;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.avue.application.migration.AvueFieldDiff.Change;
import org.flowengine.avue.application.support.AvueTableMetaService;
import org.flowengine.avue.domain.model.entity.AvueFieldMigration;
import org.flowengine.avue.domain.repository.AvueFieldMigrationRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.form.application.formdata.FormSchema;
import org.flowengine.form.application.formdata.FormSchemaParser;
import org.flowengine.form.application.formdata.FormTableManagerService;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldMetaPO;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 20261003-chenweihua：G1 字段三步迁移的应用服务（检测 → 存档 → 执行 → 回滚）
 * <p>
 * 职责边界（单一）：只做"物理表与已发布设计态的漂移修复"，
 * 加列仍归发布链路的 syncAddColumnsIfNeeded，这里绝不重复出加列计划。
 * <p>
 * 关键口径：
 * 1. plan 不落库执行，只生成 pending 记录——重新检测会替换旧 pending，
 *    已执行/已回滚的记录永久保留，审计不可覆盖；
 * 2. 执行时只跑记录里存档的 SQL，不重新生成——保证"执行过的"与"记录的"永远一致，
 *    回滚同理，重放 rollback_sql；
 * 3. 单条迁移一个事务：PG 的 DDL 可回滚，USING 转换失败（如 varchar 塞了非数字）
 *    整批语句一起回退，物理表回到迁移前状态；
 * 4. 登录人由调用方传入，服务不摸 sa-token 上下文——纯编排逻辑可脱离 Web 环境测试。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AvueFieldMigrationService {

    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_DONE = "done";
    public static final String STATUS_ROLLED_BACK = "rolled_back";

    private final AvueTableMetaService tableMetaService;
    private final FormSchemaParser schemaParser;
    private final AvueFieldMigrationRepository migrationRepository;
    private final JdbcTemplate jdbcTemplate;
    private final FormTableManagerService tableManager;

    /**
     * 漂移检测并生成迁移计划（pending 记录），返回给前端确认后才走 execute
     */
    @Transactional(rollbackFor = Exception.class)
    public List<Map<String, Object>> plan(String formKey, String actor) {
        if (formKey == null || formKey.isBlank()) {
            throw new ServiceException("表单 key 不能为空");
        }
        AvueTableMetaService.TableMeta meta = tableMetaService.resolve(formKey, null);
        if (meta == null || meta.getFields().isEmpty()) {
            throw new ServiceException("表单尚未发布生成物理表，无迁移对象：" + formKey);
        }
        FormSchema target = parseDesign(formKey);
        List<Change> changes = AvueFieldDiff.plan(meta.getFields(), target.getFields());

        // 旧 pending 作废重出：检测是基于最新设计态的，保留双份会让操作者对着过期计划执行
        migrationRepository.deletePendingByFormKey(formKey);

        List<Map<String, Object>> view = new ArrayList<>(changes.size());
        Long tableId = meta.getFields().get(0).getTableId();
        for (Change change : changes) {
            AvueFieldMigration record = buildRecord(formKey, meta, tableId, change, actor);
            migrationRepository.insert(record);
            view.add(toView(record));
        }
        log.info("[AvueMigration] 检测完成 formKey={} table={} 漂移={} 项", formKey, meta.getTableName(), view.size());
        return view;
    }

    /**
     * 执行一条迁移（重放存档的 forward SQL，单事务原子）
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> execute(Long id, String actor) {
        AvueFieldMigration record = requireRecord(id);
        if (!STATUS_PENDING.equals(record.getStatus())) {
            throw new ServiceException("该迁移计划不是待执行状态：" + record.getStatus());
        }
        if (!migrationRepository.transition(id, STATUS_PENDING, STATUS_DONE, actor, LocalDateTime.now())) {
            throw new ServiceException("迁移已被他人执行，请重新检测");
        }
        runSql(record.getForwardSql(), record.getTableName());
        // 物理列与元数据都变了，DDL 引擎的字段缓存必须整体失效，否则数据执行器还按旧白名单拼列
        tableManager.refreshCache();
        log.info("[AvueMigration] 执行成功 id={} kind={} table={} actor={}", id, record.getChangeKind(),
                record.getTableName(), actor);
        return toView(requireRecord(id));
    }

    /**
     * 回滚一条已执行的迁移（重放存档的 rollback SQL）
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> rollback(Long id, String actor) {
        AvueFieldMigration record = requireRecord(id);
        if (!STATUS_DONE.equals(record.getStatus())) {
            throw new ServiceException("只有已执行的迁移可以回滚，当前状态：" + record.getStatus());
        }
        if (!migrationRepository.transition(id, STATUS_DONE, STATUS_ROLLED_BACK, actor, LocalDateTime.now())) {
            throw new ServiceException("迁移回滚已被他人触发，请刷新后重试");
        }
        runSql(record.getRollbackSql(), record.getTableName());
        tableManager.refreshCache();
        log.info("[AvueMigration] 回滚成功 id={} kind={} actor={}", id, record.getChangeKind(), actor);
        return toView(requireRecord(id));
    }

    /** 迁移历史（列表不带脚本正文，详情看单条） */
    public List<Map<String, Object>> history(String formKey) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (AvueFieldMigration record : migrationRepository.selectByFormKey(formKey)) {
            list.add(toView(record));
        }
        return list;
    }

    // ===================== 内部实现 =====================

    private AvueFieldMigration requireRecord(Long id) {
        AvueFieldMigration record = id == null ? null : migrationRepository.selectById(id);
        if (record == null) {
            throw new ServiceException("迁移记录不存在：" + id);
        }
        return record;
    }

    /**
     * 按变更类型组装记录，归档列名带记录 id —— id 先生成再落库，
     * 保证同一列反复改名时归档列互不撞名
     */
    private AvueFieldMigration buildRecord(String formKey, AvueTableMetaService.TableMeta meta,
                                           Long tableId, Change change, String actor) {
        FrmFieldMetaPO old = change.oldMeta();
        FormSchema.FieldSchema field = change.newField();
        String table = meta.getTableName();
        long id = IdWorker.getId();
        String oldType = typeLiteral(old.getDbType(), old.getDbLength(), old.getDbDecimal());

        AvueFieldMigration record = new AvueFieldMigration()
                .setId(id)
                .setFormKey(formKey)
                .setTableId(tableId)
                .setTableName(table)
                .setFormVersion(meta.getFormVersion())
                .setChangeKind(change.kind())
                .setOldField(old.getFieldName())
                .setOldColumn(old.getDbColumn())
                .setOldType(oldType)
                .setStatus(STATUS_PENDING)
                .setCreateBy(actor)
                .setCreateTime(LocalDateTime.now())
                .setDelFlag("0");

        List<String> forward;
        List<String> rollback;
        switch (change.kind()) {
            case AvueFieldDiff.KIND_RENAME -> {
                String newType = typeLiteral(field.getDbType(), field.getDbLength(), field.getDbDecimal());
                String newColumn = "f_" + FormTableManagerService.sanitizeFieldName(field.getFieldName());
                boolean required = field.getNullable() != null && field.getNullable() == 0;
                String comment = field.getTitle() == null ? "" : field.getTitle();
                forward = AvueMigrationSql.renameForward(table, tableId, old.getDbColumn(), newColumn,
                        id, newType, field.getFieldName(), comment, required);
                rollback = AvueMigrationSql.renameRollback(table, tableId, old.getDbColumn(), newColumn,
                        id, oldType, old.getFieldName(), old.getDbComment() == null ? "" : old.getDbComment());
                record.setNewField(field.getFieldName()).setNewColumn(newColumn).setNewType(newType);
            }
            case AvueFieldDiff.KIND_DROP -> {
                forward = AvueMigrationSql.dropForward(table, tableId, old.getDbColumn(), id);
                rollback = AvueMigrationSql.dropRollback(table, tableId, id, snapshotOf(old));
            }
            case AvueFieldDiff.KIND_TYPE -> {
                String newType = typeLiteral(field.getDbType(), field.getDbLength(), field.getDbDecimal());
                forward = AvueMigrationSql.changeTypeForward(table, tableId, old.getDbColumn(), newType);
                rollback = AvueMigrationSql.changeTypeRollback(table, tableId, old.getDbColumn(), oldType);
                record.setNewField(old.getFieldName()).setNewColumn(old.getDbColumn()).setNewType(newType);
            }
            default -> throw new ServiceException("未知漂移类型：" + change.kind());
        }
        return record.setForwardSql(joinSql(forward)).setRollbackSql(joinSql(rollback));
    }

    private static AvueMigrationSql.MetaSnapshot snapshotOf(FrmFieldMetaPO meta) {
        return new AvueMigrationSql.MetaSnapshot()
                .setFieldName(meta.getFieldName())
                .setDbColumn(meta.getDbColumn())
                .setDbType(meta.getDbType())
                .setDbLength(meta.getDbLength())
                .setDbDecimal(meta.getDbDecimal())
                .setNullable(meta.getNullable() == null ? 1 : (int) meta.getNullable())
                .setDbComment(meta.getDbComment())
                .setDefaultValue(meta.getDefaultValue())
                .setOrdinal(meta.getOrdinal())
                .setWidgetType(meta.getWidgetType());
    }

    /** 元数据表里 db_type/db_length/db_decimal 分开存，还原成引擎的类型字面量再比较/生成 */
    private static String typeLiteral(String dbType, Integer dbLength, Integer dbDecimal) {
        String type = dbType == null ? "" : dbType.toUpperCase(Locale.ROOT);
        // 元数据口径优先：NUMERIC 已登记的长度/小数位要原样还原，不能被默认值改写
        if ("NUMERIC".equals(type) && dbLength != null) {
            return "NUMERIC(" + dbLength + "," + (dbDecimal == null ? 0 : dbDecimal) + ")";
        }
        if ("VARCHAR".equals(type) && dbLength != null) {
            return "VARCHAR(" + dbLength + ")";
        }
        return AvueMigrationSql.columnTypeLiteral(null, type, dbLength, dbDecimal);
    }

    /**
     * 目标 schema 取自"最新发布的设计态"：迁移的意义就是让物理表追上设计器里已发布的内容
     */
    private FormSchema parseDesign(String formKey) {
        String rawId = FormTableManagerService.extractFormIdFromFormKey(formKey);
        Integer formId;
        try {
            formId = Integer.valueOf(rawId.trim());
        } catch (Exception e) {
            throw new ServiceException("无法从表单 key 解析表单 ID：" + formKey);
        }
        List<Integer> versions = jdbcTemplate.queryForList(
                "SELECT form_version FROM form_design_content WHERE form_id = ? AND del_flag = 0 "
                        + "ORDER BY form_version DESC LIMIT 1", Integer.class, formId);
        if (versions.isEmpty()) {
            throw new ServiceException("表单设计内容不存在，无法检测漂移，formId=" + formId);
        }
        return schemaParser.parseFromFormDesign(formId, versions.get(0));
    }

    private void runSql(String sqlText, String table) {
        if (sqlText == null || sqlText.isBlank()) {
            throw new ServiceException("迁移脚本缺失，拒绝执行");
        }
        for (String line : sqlText.split("\n")) {
            if (!line.isBlank()) {
                jdbcTemplate.execute(line);
            }
        }
        log.debug("[AvueMigration] 物理表 {} 的脚本执行完毕", table);
    }

    private static String joinSql(List<String> sqls) {
        return String.join("\n", sqls);
    }

    private Map<String, Object> toView(AvueFieldMigration record) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", String.valueOf(record.getId()));
        view.put("formKey", record.getFormKey());
        view.put("tableName", record.getTableName());
        view.put("changeKind", record.getChangeKind());
        view.put("oldField", record.getOldField());
        view.put("newField", record.getNewField());
        view.put("oldType", record.getOldType());
        view.put("newType", record.getNewType());
        view.put("status", record.getStatus());
        view.put("createTime", record.getCreateTime() == null ? "" : record.getCreateTime().toString());
        view.put("executedAt", record.getExecutedAt() == null ? "" : record.getExecutedAt().toString());
        return view;
    }
}
