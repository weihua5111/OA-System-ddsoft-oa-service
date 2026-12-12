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
 * CRM 回款计划持久化对象（fe_crm_payment_plan）。
 * 表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO（领域层红线 R1/R3）。
 *
 * <p>主键用雪花 ID（@TableId(type = IdType.ASSIGN_ID)）；条件查询全走 LambdaQueryWrapper，零 XML、零裸 SQL。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_payment_plan", autoResultMap = true)
public class FeCrmPaymentPlanPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String planNo;

    private Long customerId;

    private String customerName;

    private Long orderId;

    private String orderNo;

    private BigDecimal planAmount;

    private BigDecimal receivedAmount;

    private LocalDate planDate;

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

    /** 回款期次（同订单内按计划回款日期先后，1 起） */
    private Integer period;

    /** 归属部门（财务域「下属」页签按此列收敛） */
    private Long deptId;

}
