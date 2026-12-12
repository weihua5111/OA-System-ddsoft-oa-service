package org.flowengine.crm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 10）
 * CRM 客户归属变更流水持久化对象（fe_crm_customer_ownership）。
 *
 * <p>规范 R1/R2：表映射注解只允许出现在 infrastructure 侧，领域实体保持纯 POJO。
 *
 * <p><b>tenant_id 故意不在这里赋值</b>：多租户拦截器会在 INSERT 语句里缺少该列时自动补上当前租户。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_customer_ownership", autoResultMap = true)
public class FeCrmCustomerOwnershipPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long customerId;

    private String customerName;

    private String customerType;

    private String customerStatus;

    private String industry;

    private Long ownerId;

    private String ownerName;

    private Long previousOwnerId;

    private String previousOwnerName;

    private String isPublic;

    private LocalDate protectStart;

    private LocalDate protectEnd;

    private String actionType;

    private String reason;

    private Long operatorId;

    private String operatorName;

    private Long deptId;

    private LocalDateTime operateTime;

    private String delFlag;

    private String tenantId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
