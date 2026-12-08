package org.flowengine.form.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.Data;
import org.flowengine.form.domain.model.formdata.PhysicalTable;

import java.time.LocalDateTime;

/**
 * 一张物理表 = 一行；元数据记录 formKey/version → tableName 的映射
 */
@Data
@TableName(value = "fe_frm_physical_table", autoResultMap = true)
public class FrmPhysicalTablePO implements PhysicalTable {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 表单 key（拼音短码，限长 30 字符） */
    private String formKey;

    /** 表单版本 */
    private Integer formVersion;

    /** 物理表名（fe_frm_xxx_v1） */
    private String tableName;

    /** 物理表中文注释 */
    private String tableComment;

    /** 字段 schema 快照（JSONB） */
    @TableField(value = "schema_json", typeHandler = JacksonTypeHandler.class)
    private java.util.List<java.util.Map<String, Object>> schemaJson;

    /** 关联的 proc_key 列表（JSONB） */
    @TableField(value = "proc_keys", typeHandler = JacksonTypeHandler.class)
    private java.util.List<String> procKeys;

    /** 1=active, 0=disabled */
    private Short status;

    /** 是否当前激活版本（一个 formKey 只允许一个 version=1） */
    private Short activated;

    /** 已写入数据行数（缓存字段，定时刷新） */
    private Long recordCount;

    private String createdBy;

    private LocalDateTime createdTime;

    private LocalDateTime updatedTime;
}
