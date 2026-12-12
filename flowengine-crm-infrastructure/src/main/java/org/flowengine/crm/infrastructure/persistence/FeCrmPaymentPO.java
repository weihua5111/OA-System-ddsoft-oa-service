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
 * CRM 回款单持久化对象（fe_crm_payment）。
 * 表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO（领域层红线 R1/R3）。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_payment", autoResultMap = true)
public class FeCrmPaymentPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String paymentNo;

    private Long customerId;

    private String customerName;

    private Long orderId;

    private String orderNo;

    private BigDecimal amount;

    private LocalDate paymentDate;

    private String method;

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

    /** 回款期次（对应回款计划的第几期，1 起） */
    private Integer period;

    /** 回款类型：full 全款 / partial 部分回款 */
    private String paymentType;

    /** 提交时间（单据提交进入审批的时刻） */
    private LocalDateTime applyTime;

    /** 审批时间（审批通过或驳回的时刻） */
    private LocalDateTime approveTime;

    /** 归属部门（财务域「下属」页签按此列收敛） */
    private Long deptId;

    /** 1 置顶（BP-14：置顶的记录在列表里排最前） */
    private String isTop;

}
