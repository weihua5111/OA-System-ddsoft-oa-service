package org.flowengine.crm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * CRM 费用持久化对象（fe_crm_expense）。
 * 表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO（领域层红线 R1/R3）。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_expense", autoResultMap = true)
public class FeCrmExpensePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String expenseNo;

    private Long customerId;

    private String customerName;

    private Long opportunityId;

    private String opportunityName;

    private Long orderId;

    private String expenseType;

    private BigDecimal amount;

    private LocalDate expenseDate;

    private String status;

    private Long reimbursementId;

    private Long ownerId;

    private String ownerName;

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

    /** 费用名称（原型列表默认列） */
    private String expenseName;

    /** 费用描述（与 remark 备注并列） */
    private String description;

    /** 归属部门（财务域「下属」页签按此列收敛） */
    private Long deptId;

}
