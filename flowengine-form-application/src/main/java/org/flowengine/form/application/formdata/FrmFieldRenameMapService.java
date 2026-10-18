package org.flowengine.form.application.formdata;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.form.infrastructure.mapper.FrmFieldMetaMapper;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldMetaPO;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldRenameMapPO;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.form.infrastructure.mapper.FrmFieldRenameMapMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261013-chenweihua: 字段关联映射服务（批次 B5 / F5.2 F5.3 F5.4 后端）
 *
 * <p>解决的问题：用户删了「备注」组件又新建一个同名的「备注」。
 * 物理表列不删是既定原则（用户第 5 条需求），所以新组件会落在一个新列上，
 * 读到的是空值，而用户期望看到历史值。</p>
 *
 * <p><b>解决方式</b>：不做数据迁移，也不改名物理列。
 * 只记录「新字段名 → 读旧字段的列」这条映射，读取时按映射改列名。
 * 好处是零数据搬运、随时可撤销；代价是映射表是权威来源，读路径必须接上。</p>
 *
 * <p><b>为什么默认不自动关联</b>：两个都叫「备注」的字段，语义可能完全不同
 * （一个是给申请人填的备注，一个是审批意见）。自动合并等于替用户做语义猜测，
 * 而猜错的后果是用户看到别人的数据。因此关联必须由用户显式选择。</p>
 *
 * @author chenweihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FrmFieldRenameMapService {

    /** lifecycle 的两个取值（与 fe_frm_field_meta.lifecycle 一致） */
    public static final String LIFECYCLE_ACTIVE = "ACTIVE";
    public static final String LIFECYCLE_RETIRED = "RETIRED";

    private final FrmFieldRenameMapMapper renameMapMapper;
    private final FrmFieldMetaMapper fieldMetaMapper;
    private final JdbcTemplate jdbcTemplate;

    // =================================================================
    // 读路径（F5.3）
    // =================================================================

    /**
     * 读取某表单的全部字段关联映射。
     *
     * @return new_field → old_field 的映射；无映射时返回空 Map（<b>不返回 null</b>）
     */
    public Map<String, String> loadRenameMappings(String formKey) {
        if (formKey == null || formKey.isBlank()) {
            return Collections.emptyMap();
        }
        try {
            List<FrmFieldRenameMapPO> list = renameMapMapper.selectList(
                new LambdaQueryWrapper<FrmFieldRenameMapPO>()
                    .eq(FrmFieldRenameMapPO::getFormKey, formKey));
            if (list == null || list.isEmpty()) {
                return Collections.emptyMap();
            }
            Map<String, String> mappings = new HashMap<>();
            for (FrmFieldRenameMapPO po : list) {
                if (po.getNewField() == null || po.getOldField() == null) {
                    continue;
                }
                mappings.put(po.getNewField(), po.getOldField());
            }
            return mappings;
        } catch (Exception e) {
            // 🔴 读路径必须可降级：映射表读不到时按"无映射"处理（读新列），
            //    而不是抛异常让整个表单打不开。
            //    降级方向是安全的：多显示一个空字段，远好过整页报错。
            //    ⚠️ 但日志必须 error 级 —— 静默降级会把"映射表挂了"伪装成"没有关联"。
            log.error("[FrmFieldRenameMap] 读取映射失败，按无映射处理 formKey={}", formKey, e);
            return Collections.emptyMap();
        }
    }

    /**
     * 取某字段实际应读取的<b>物理列名</b>。
     *
     * <p>注意返回的是 dbColumn（{@code f_xxx}）而不是 fieldName：
     * 读取路径最终是拼 SQL，只能用列名。</p>
     *
     * @param fieldMetaList 当前物理表的字段元数据
     * @return 该字段对应的列名；有映射用旧列，无映射用自己这一列
     */
    public String resolveDbColumn(List<FrmFieldMetaPO> fieldMetaList,
                                  Map<String, String> renameMappings,
                                  String fieldName) {
        if (fieldName == null) {
            return null;
        }
        String targetField = (renameMappings != null && renameMappings.containsKey(fieldName))
            ? renameMappings.get(fieldName)
            : fieldName;
        if (fieldMetaList == null || fieldMetaList.isEmpty()) {
            // 没有元数据时只能按约定拼列名（物理列统一 f_ 前缀）
            return "f_" + targetField;
        }
        return fieldMetaList.stream()
            .filter(f -> targetField.equals(f.getFieldName()))
            .map(FrmFieldMetaPO::getDbColumn)
            .findFirst()
            .orElse("f_" + targetField);
    }

    // =================================================================
    // 写路径（F5.4）
    // =================================================================

    /**
     * 保存一条字段关联映射。
     *
     * <p>三项校验（《规范》§5.2：手写校验 + {@link ServiceException}，不引 {@code @Valid}）：
     * <ol>
     *   <li>newField 必须存在且当前为 ACTIVE；</li>
     *   <li>oldField 必须存在且当前为 RETIRED；</li>
     *   <li>同一 newField 只能有一条映射（唯一约束兜底，但要先给友好错误）。</li>
     * </ol>
     *
     * <p>为什么第 3 条要在应用层判而只靠数据库约束：约束冲突会冒泡成
     * {@code DuplicateKeyException}，用户看到的是 500 与一段 SQL 错误信息，
     * 完全不知道该改什么。这里改成明确的业务提示。</p>
     *
     * @return 保存后的映射记录
     */
    @Transactional
    public FrmFieldRenameMapPO saveMapping(String formKey, String newField, String oldField,
                                           Integer oldVersion, String operator) {
        // ---- 基础校验 ----
        if (formKey == null || formKey.isBlank()) {
            throw new ServiceException("formKey 不能为空");
        }
        if (newField == null || newField.isBlank()) {
            throw new ServiceException("newField 不能为空");
        }
        if (oldField == null || oldField.isBlank()) {
            throw new ServiceException("oldField 不能为空");
        }
        if (newField.equals(oldField)) {
            // 🔴 自关联会让同一列被当成两个字段读，表现为字段值莫名重复且无报错
            throw new ServiceException("不能把字段关联到自身");
        }

        // ---- 校验 newField 当前为 ACTIVE ----
        List<FrmFieldMetaPO> newMetas = queryFieldMetas(formKey, newField);
        if (newMetas.isEmpty()) {
            throw new ServiceException("新字段不存在: " + newField);
        }
        boolean newActive = newMetas.stream()
            .anyMatch(m -> LIFECYCLE_ACTIVE.equalsIgnoreCase(nullToEmpty(m.getLifecycle())));
        if (!newActive) {
            throw new ServiceException("新字段必须处于 ACTIVE 状态才能被关联: " + newField);
        }

        // ---- 校验 oldField 当前为 RETIRED ----
        List<FrmFieldMetaPO> oldMetas = queryFieldMetas(formKey, oldField);
        if (oldMetas.isEmpty()) {
            throw new ServiceException("历史字段不存在: " + oldField);
        }
        boolean oldRetired = oldMetas.stream()
            .anyMatch(m -> LIFECYCLE_RETIRED.equalsIgnoreCase(nullToEmpty(m.getLifecycle())));
        if (!oldRetired) {
            throw new ServiceException("只能关联到已退役（RETIRED）的历史字段: " + oldField);
        }

        // ---- 同一 newField 只能有一条映射 ----
        FrmFieldRenameMapPO existing = renameMapMapper.selectOne(
            new LambdaQueryWrapper<FrmFieldRenameMapPO>()
                .eq(FrmFieldRenameMapPO::getFormKey, formKey)
                .eq(FrmFieldRenameMapPO::getNewField, newField));
        if (existing != null) {
            throw new ServiceException("该字段已有关联映射，请先删除再重新关联: " + newField);
        }

        // ---- 落库 ----
        FrmFieldRenameMapPO po = new FrmFieldRenameMapPO();
        po.setFormKey(formKey);
        po.setNewField(newField);
        po.setOldField(oldField);
        po.setOldVersion(resolveOldVersion(oldMetas, oldVersion));
        // 冗余快照历史列名：优先取退役记录自己的 dbColumn
        po.setOldDbColumn(oldMetas.stream()
            .filter(m -> LIFECYCLE_RETIRED.equalsIgnoreCase(nullToEmpty(m.getLifecycle())))
            .map(FrmFieldMetaPO::getDbColumn)
            .findFirst()
            .orElseGet(() -> oldMetas.get(0).getDbColumn()));
        po.setCreatedBy(operator);
        po.setCreateTime(java.time.LocalDateTime.now());
        // 20261018-chenweihua-安全整改（M-7）：tenant_id 由硬编码 '000000' 改为真实租户号。
        // 与动态数据表不同，fe_frm_field_rename 是**元数据表**（在
        // PlusTenantLineHandler.FRM_META_TABLE_PREFIXES 的黑名单里），走 MP、会被
        // TenantLineInnerInterceptor 注入真实租户条件。原先这里显式写死 '000000'，
        // 于是「写得进、读不到」：非默认租户插入的行，读取时按真实租户过滤直接消失。
        po.setTenantId(TenantHelper.getTenantIdOrDefault());
        renameMapMapper.insert(po);

        log.info("[FrmFieldRenameMap] ✅ 保存关联 formKey={}, newField={} → oldField={}, oldVersion={}",
            formKey, newField, oldField, po.getOldVersion());
        return po;
    }

    /**
     * 删除一条关联映射（撤销关联）。
     *
     * <p>🔴 删「一条」而不是「该表单的全部」：映射是用户逐个确认的结果，
     * 误删会让其它已经关联好的字段一起失效，而且用户看不出发生了什么。</p>
     *
     * @return 是否确实删掉了（false = 本来就没有这条映射，接口据此返回更友好的提示）
     */
    @Transactional
    public boolean deleteMapping(String formKey, String newField) {
        if (formKey == null || formKey.isBlank() || newField == null || newField.isBlank()) {
            throw new ServiceException("formKey 与 newField 不能为空");
        }
        int rows = renameMapMapper.delete(
            new LambdaQueryWrapper<FrmFieldRenameMapPO>()
                .eq(FrmFieldRenameMapPO::getFormKey, formKey)
                .eq(FrmFieldRenameMapPO::getNewField, newField));
        if (rows > 0) {
            log.info("[FrmFieldRenameMap] ✅ 删除关联 formKey={}, newField={}", formKey, newField);
        }
        return rows > 0;
    }

    /** 查某表单下某 field 名的全部元数据记录（跨版本可能有多条） */
    private List<FrmFieldMetaPO> queryFieldMetas(String formKey, String fieldName) {
        try {
            return fieldMetaMapper.selectList(
                new LambdaQueryWrapper<FrmFieldMetaPO>()
                    .eq(FrmFieldMetaPO::getFieldName, fieldName)
                    .inSql(FrmFieldMetaPO::getTableId,
                        "SELECT id FROM fe_frm_physical_table WHERE form_key = '" + escapeSql(formKey) + "'"));
        } catch (Exception e) {
            log.error("[FrmFieldRenameMap] 查字段元数据失败 formKey={}, field={}", formKey, fieldName, e);
            throw new ServiceException("查询字段元数据失败: " + e.getMessage());
        }
    }

    /**
     * 推断历史字段所在版本。
     *
     * <p>优先用调用方传入的值；没传时从退役记录的 table_id 反查。
     * 传错版本会导致血缘查询指向错误的表，所以这里宁可查一次库也不擅自用默认 1。</p>
     */
    private Integer resolveOldVersion(List<FrmFieldMetaPO> oldMetas, Integer oldVersion) {
        if (oldVersion != null && oldVersion > 0) {
            return oldVersion;
        }
        return oldMetas.stream()
            .map(FrmFieldMetaPO::getTableId)
            .filter(java.util.Objects::nonNull)
            .findFirst()
            .map(tableId -> queryVersionByTableId(tableId))
            .orElse(1);
    }

    private Integer queryVersionByTableId(Long tableId) {
        try {
            List<Integer> versions = jdbcTemplate.queryForList(
                "SELECT form_version FROM fe_frm_physical_table WHERE id = ?",
                Integer.class, tableId);
            return versions.isEmpty() ? 1 : versions.get(0);
        } catch (Exception e) {
            // 反查失败不应阻断保存：版本信息只用于血缘展示，缺失时退回 v1
            log.warn("[FrmFieldRenameMap] 反查历史版本失败 tableId={}，退回 v1", tableId, e);
            return 1;
        }
    }

    /** SQL 字面量转义（用于 inSql 的字符串拼接） */
    private String escapeSql(String v) {
        return v == null ? "" : v.replace("'", "''");
    }

    private String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
