package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 合同变更字段差异实体（前端 {@code ChangeDiff}）
 *
 * <p>20261104-chenweihua {@code field} 作裸列名在 PostgreSQL 可行（非保留字），
 * MyBatis-Plus 生成的 SQL 不带引号，不需要 {@code @TableField} 转义。</p>
 */
@Data
@Accessors(chain = true)
@TableName("sys_contract_change_diff")
public class SysContractChangeDiff implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long changeId;

    /** 冗余合同ID，只为删合同时一条 UPDATE 级联清理 */
    private Long contractId;

    /** 字段英文名 */
    private String field;

    /** 字段中文名，展示用 */
    private String fieldName;

    private String oldValue;
    private String newValue;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;
}
