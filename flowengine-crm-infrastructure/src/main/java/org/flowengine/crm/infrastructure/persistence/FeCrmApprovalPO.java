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

    /* ---------------------------------------------------------------------
     * 办公申请单专有字段（BP-03）
     *
     * 20261103-chenweihua：对应迁移 V20261104_05__crm_apply_fields.sql。
     * 这些列原先只存在于 form_data(jsonb) 里，导致原型的列头筛选与排序都做不了。
     * 驼峰 → 下划线的映射由 MyBatis-Plus 默认开启，与本 PO 其它列同一套规则。
     * --------------------------------------------------------------------- */

    /** 申请单起止时间（请假 / 出差） */
    private LocalDateTime startTime;

    /** 申请单结束时间（请假 / 出差） */
    private LocalDateTime endTime;

    /** 紧急状态（借款 / 请示） */
    private String urgency;

    /** 请假类型 */
    private String leaveType;

    /** 请假天数 */
    private BigDecimal leaveDays;

    /** 请假原因 */
    private String leaveReason;

    /** 出差天数 */
    private BigDecimal travelDays;

    /** 出差原因 */
    private String travelReason;

    /** 出差地址 */
    private String travelAddress;

    /** 出差费用预算 */
    private BigDecimal travelBudget;

    /** 借款类型 */
    private String loanType;

    /** 借款金额 */
    private BigDecimal loanAmount;

    /** 借款原因 */
    private String loanReason;

    /** 请示内容 */
    private String instructContent;

    /** 拜访客户名称 */
    private String visitCustomer;

    /** 拜访事由 */
    private String visitReason;

    /** 拜访时间 */
    private LocalDateTime visitTime;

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
