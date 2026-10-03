package org.flowengine.avue.application.migration;

import org.flowengine.form.application.formdata.FormSchema;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldMetaPO;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 20261003-chenweihua：G1 结构漂移检测（纯函数，不碰库）
 * <p>
 * 物理表与设计态 schema 对不上时只有三种真相，判定从严：
 * - rename：消失列的中文标题（db_comment）与某个新增字段相同，且类型签名相同；
 *   三条件缺一不可，猜错就是把还在用的列归档掉。
 * - drop：消失列凑不齐改名条件，按删除归档（RENAME 成 _arc_ 列，不 DROP，可回滚）。
 * - type：同名字段的类型签名（dbType+长度+小数位）不同，走 ALTER COLUMN TYPE USING。
 * <p>
 * 新增列不在这里出计划：发布链路的 syncAddColumnsIfNeeded 已经负责 ADD COLUMN，
 * 迁移器再出一份就是双加列。
 */
public final class AvueFieldDiff {

    public static final String KIND_RENAME = "rename";
    public static final String KIND_DROP = "drop";
    public static final String KIND_TYPE = "type";

    private AvueFieldDiff() {
    }

    /**
     * 一条漂移变更
     *
     * @param kind     rename / drop / type
     * @param oldMeta  物理表现存列的元数据快照（回滚与归档名都从这里取）
     * @param newField 目标字段（drop 为 null）
     */
    public record Change(String kind, FrmFieldMetaPO oldMeta, FormSchema.FieldSchema newField) {
    }

    /**
     * 对比现存列与设计态目标字段，产出变更计划
     *
     * @param existing fe_frm_field_meta 已登记列（含归档列也可以传，内部会跳过）
     * @param target   目标 schema 字段（FormSchemaParser 解析设计态所得）
     */
    public static List<Change> plan(List<FrmFieldMetaPO> existing, List<FormSchema.FieldSchema> target) {
        if (existing == null || existing.isEmpty() || target == null) {
            return List.of();
        }
        Set<String> existingNames = new HashSet<>();
        for (FrmFieldMetaPO meta : existing) {
            if (!AvueMigrationSql.isArchived(meta.getDbColumn()) && meta.getFieldName() != null) {
                existingNames.add(meta.getFieldName());
            }
        }
        Map<String, FormSchema.FieldSchema> targetByName = new LinkedHashMap<>();
        for (FormSchema.FieldSchema field : target) {
            if (field.getFieldName() != null) {
                targetByName.putIfAbsent(field.getFieldName(), field);
            }
        }

        List<Change> changes = new ArrayList<>();
        // 被改名匹配消费掉的目标字段，不再视为"待新增"
        Set<String> consumed = new HashSet<>();
        for (FrmFieldMetaPO meta : existing) {
            if (AvueMigrationSql.isArchived(meta.getDbColumn()) || meta.getFieldName() == null) {
                continue;
            }
            FormSchema.FieldSchema sameName = targetByName.get(meta.getFieldName());
            if (sameName != null) {
                if (!signature(meta.getDbType(), meta.getDbLength(), meta.getDbDecimal())
                        .equals(signature(sameName.getDbType(), sameName.getDbLength(), sameName.getDbDecimal()))) {
                    changes.add(new Change(KIND_TYPE, meta, sameName));
                }
                continue;
            }
            FormSchema.FieldSchema match = findRenameMatch(meta, target, existingNames, consumed);
            if (match != null) {
                consumed.add(match.getFieldName());
                changes.add(new Change(KIND_RENAME, meta, match));
            } else {
                changes.add(new Change(KIND_DROP, meta, null));
            }
        }
        return changes;
    }

    /**
     * 改名候选：标题相同 + 类型签名相同；空标题直接排除——
     * form-create 分组节点常没有 title，参与匹配会批量误归档
     */
    private static FormSchema.FieldSchema findRenameMatch(FrmFieldMetaPO meta,
                                                          List<FormSchema.FieldSchema> target,
                                                          Set<String> existingNames, Set<String> consumed) {
        String title = meta.getDbComment();
        if (title == null || title.isBlank()) {
            return null;
        }
        String oldSignature = signature(meta.getDbType(), meta.getDbLength(), meta.getDbDecimal());
        for (FormSchema.FieldSchema field : target) {
            String name = field.getFieldName();
            if (name == null || existingNames.contains(name) || consumed.contains(name)) {
                continue;
            }
            if (!title.equals(field.getTitle())) {
                continue;
            }
            if (!oldSignature.equals(signature(field.getDbType(), field.getDbLength(), field.getDbDecimal()))) {
                continue;
            }
            return field;
        }
        return null;
    }

    /**
     * 类型签名：归一化成 DDL 引擎的类型字面量再比——
     * VARCHAR 255 与 varchar(255)/NULL 长度这类表示差异不算漂移
     */
    private static String signature(String dbType, Integer dbLength, Integer dbDecimal) {
        return AvueMigrationSql.columnTypeLiteral(null, dbType, dbLength, dbDecimal);
    }
}
