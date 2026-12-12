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
 * CRM 退款单持久化对象（fe_crm_refund）。
 * 表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO（领域层红线 R1/R3）。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_refund", autoResultMap = true)
public class FeCrmRefundPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String refundNo;

    private Long customerId;

    private String customerName;

    private Long orderId;

    private String orderNo;

    private BigDecimal amount;

    private LocalDate refundDate;

    private String reason;

    private String status;

    private Long approvalId;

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

    /** 退款方式：transfer 转账 / cash 现金 / check 支票 / other 其它 */
    private String method;

    /** 联系人姓名 */
    private String contactName;

    /** 退款描述（与 reason 退款原因并列） */
    private String description;

    /** 提交时间 */
    private LocalDateTime applyTime;

    /** 归属部门（财务域「下属」页签按此列收敛） */
    private Long deptId;

}
