package org.flowengine.infrastructure.avue.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** fe_avue_field_migration 持久化对象（M4 avue 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("fe_avue_field_migration")
public class AvueFieldMigrationPO {

    @TableId(type = IdType.ASSIGN_ID)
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
