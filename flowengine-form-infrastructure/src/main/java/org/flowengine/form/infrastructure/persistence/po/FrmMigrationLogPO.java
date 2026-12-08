package org.flowengine.form.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import org.flowengine.form.domain.model.formdata.MigrationLog;

import java.time.LocalDateTime;

/**
 * 记录 Flowable act_ru_variable / act_hi_varinst → 物理业务表 的迁移过程
 */
@Data
@TableName("fe_frm_migration_log")
public class FrmMigrationLogPO implements MigrationLog {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private String formKey;
    private Integer formVersion;

    @TableField("target_table")
    private String targetTable;

    @TableField("inst_id")
    private String instId;

    /** FLOWABLE_RU / FLOWABLE_HI / DRAFT / MANUAL */
    private String source;

    /** 1=成功, 0=失败 */
    private Short success;

    @TableField("migrated_vars")
    private Integer migratedVars;

    @TableField("skipped_vars")
    private Integer skippedVars;

    @TableField("error_message")
    private String errorMessage;

    @TableField("executed_at")
    private LocalDateTime executedAt;
}
