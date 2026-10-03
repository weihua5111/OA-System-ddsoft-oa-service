package org.flowengine.avue.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20261003-chenweihua：G1 字段三步迁移的执行记录
 * <p>
 * 为什么值得单独一张表：迁移改的是物理结构，出错时"当时执行了什么、能否原路退回"
 * 必须可审计——forward_sql 在执行前落盘、rollback_sql 同记录存档，
 * 回滚不重新生成 SQL，只重放执行当时的那一份，杜绝"回滚脚本和执行脚本对不上"。
 */
@Data
@Accessors(chain = true)
@TableName("fe_avue_field_migration")
public class AvueFieldMigration implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String formKey;

    /** 物理表 id（fe_frm_physical_table.id）：元数据同步 SQL 的 WHERE 条件 */
    private Long tableId;

    private String tableName;

    private Integer formVersion;

    /** rename=改名 drop=删字段 type=改类型 */
    private String changeKind;

    private String oldField;

    private String newField;

    private String oldColumn;

    private String newColumn;

    /** 归一化类型字面量，如 VARCHAR(255) */
    private String oldType;

    private String newType;

    /** 正向脚本，一条语句一行 */
    private String forwardSql;

    /** 回滚脚本，一条语句一行 */
    private String rollbackSql;

    /** pending=待执行 done=已执行 rolled_back=已回滚 */
    private String status;

    private String createBy;

    private LocalDateTime createTime;

    private String executedBy;

    private LocalDateTime executedAt;

    private String delFlag;
}
