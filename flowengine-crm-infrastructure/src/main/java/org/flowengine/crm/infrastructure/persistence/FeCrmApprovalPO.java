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
 * 20261026-chenweihua
 * CRM 审批单持久化对象（fe_crm_approval）。
 *
 * <p>规范 R1/R2：表映射注解只允许出现在 infrastructure 侧，领域实体保持纯 POJO。
 *
 * <p><b>jsonb 列必须逐个标注 {@code @TableField(typeHandler = JsonbTypeHandler.class)}</b>：
 * MyBatis 默认用 setString 绑定参数，而 PostgreSQL 的 jsonb 列不接受 character varying 参数，
 * 实测直接报「列的类型为 jsonb，但表达式的类型是 character varying」。
 *
 * <p><b>tenant_id 故意不在这里赋值</b>：多租户拦截器会在 INSERT 语句里缺少该列时自动补上当前租户；
 * 若实体自带 tenant_id，拦截器会跳过（避免同一列被指定两次），
 * 那就得由应用层保证写进去的租户号与当前租户一致 —— 与其两处维护，不如交给拦截器。
 */
@Data
@Accessors(chain = true)
@TableName("fe_crm_approval")
public class FeCrmApprovalPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String serialNo;

    private String bizType;

    private Long bizId;

    private String bizName;

    private BigDecimal bizAmount;

    private Long applicantId;

    private String applicantName;

    private Long deptId;

    private String status;

    private Long currentApproverId;

    private String currentApproverName;

    private LocalDateTime applyTime;

    private LocalDateTime approveTime;

    private String approveRemark;

    @TableField(value = "form_data", typeHandler = JsonbTypeHandler.class)
    private String formData;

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
