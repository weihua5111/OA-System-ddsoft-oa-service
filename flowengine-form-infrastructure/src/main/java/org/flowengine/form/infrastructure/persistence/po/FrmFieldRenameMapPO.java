package org.flowengine.form.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import org.flowengine.form.domain.model.formdata.FieldRenameMap;

import java.time.LocalDateTime;

/**
 * 字段关联映射（新建同名字段 → 历史退役字段）
 *
 * <p>解决的问题：用户删了「备注」组件又新建一个同名的「备注」，
 * 由于物理表列不删，新组件会读到<b>新列的空值</b>，而用户期望看到历史值。
 * 本表记录显式关联，读取时新组件改读旧字段的列 ⇒ 历史值立即可见，无需数据迁移。</p>
 *
 * <p>语义澄清：本表<b>不记录物理列改名</b>。物理列始终保留原名，
 * 关联只影响"新字段名 → 读哪一列"的映射方向。</p>
 *
 */
@Data
@TableName("fe_frm_field_rename_map")
public class FrmFieldRenameMapPO implements FieldRenameMap {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 表单 key（fd_1 等） */
    private String formKey;

    /** 新组件的 field 名（唯一性约束的组成列：同一表单内只能有一条） */
    private String newField;

    /** 关联到的历史退役 field 名 */
    private String oldField;

    /** 历史字段所在版本 */
    private Integer oldVersion;

    /**
     * 历史字段的物理列名（冗余快照）。
     *
     * <p>为什么冗余存一份：每次读映射都回查 fe_frm_field_meta 是一次额外查询；
     * 更重要的是，若元数据被清理，回查会返回空，映射就静默失效。
     * 存一份快照让"这条关联指向哪一列"是自解释的。</p>
     */
    private String oldDbColumn;

    /** 操作人 */
    private String createdBy;

    private LocalDateTime createTime;

    /** 租户占位（与动态表一致：VARCHAR(20)，写 '000000'） */
    private String tenantId;
}
