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
 * CRM 发票持久化对象（fe_crm_invoice）。
 * 表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO（领域层红线 R1/R3）。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_invoice", autoResultMap = true)
public class FeCrmInvoicePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String invoiceNo;

    private String invoiceCode;

    private Long customerId;

    private String customerName;

    private Long orderId;

    private String orderNo;

    private BigDecimal amount;

    private BigDecimal taxAmount;

    private String invoiceType;

    private LocalDate invoiceDate;

    private String status;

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

    /** 备注信息（与 remark 票据内容并列） */
    private String remarkInfo;

    /** 订单归属人 id（原型「订单所属人员」列取订单的归属人） */
    private Long orderOwnerId;

    /** 归属部门（财务域「下属」页签按此列收敛） */
    private Long deptId;

}
