package org.flowengine.crm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * CRM 报销单持久化对象（fe_crm_reimbursement）。
 * 表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO（领域层红线 R1/R3）。
 *
 * <p>expense_ids 是 jsonb 列：库侧用 String 承接并挂 JsonbTypeHandler ——
 * MyBatis 默认按 character varying 绑参，PG 的 jsonb 列不接收 varchar 会直接报错，
 * JsonbTypeHandler 走 setObject(OTHER) 让 PG 自行完成转换（见该 handler 的注释）。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_reimbursement", autoResultMap = true)
public class FeCrmReimbursementPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String reimbursementNo;

    private Long applicantId;

    private String applicantName;

    private Long deptId;

    private BigDecimal amount;

    private String status;

    private LocalDateTime applyTime;

    private LocalDateTime approveTime;

    private Long approvalId;

    /** 关联费用 id 列表（jsonb，存 JSON 数组文本） */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String expenseIds;

    private String remark;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    private Long updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
