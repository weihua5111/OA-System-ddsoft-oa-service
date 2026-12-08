package org.flowengine.form.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import org.flowengine.form.domain.model.formdata.DdlLog;

import java.time.LocalDateTime;

/**
 * 操作审计
 * 记录所有动态建表/加列/删表操作（含成功/失败原因）
 */
@Data
@TableName("fe_frm_ddl_log")
public class FrmDdlLogPO implements DdlLog {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private String formKey;
    private Integer formVersion;

    /** CREATE_TABLE / ADD_COLUMN / DROP_TABLE / TRUNCATE */
    private String ddlType;

    private String ddlSql;

    @TableField("target_table")
    private String targetTable;

    @TableField("executed_by")
    private String executedBy;

    @TableField("executed_at")
    private LocalDateTime executedAt;

    /** 1=成功, 0=失败 */
    private Short success;

    @TableField("error_message")
    private String errorMessage;

    @TableField("duration_ms")
    private Integer durationMs;
}
