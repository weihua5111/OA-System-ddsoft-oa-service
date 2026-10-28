package org.flowengine.crm.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * CRM 报销单。
 * 20261026-chenweihua：expense_ids 在库里是 jsonb 数组（契约 §2.1），
 * 领域层用 List&lt;String&gt; 承接而不是裸字符串 ——
 * 前端按 string[] 解析，裸字符串会让前端每次都要自己 split/json.parse，出错无提示。
 *
 * <p>本实体为纯 POJO，<b>不带任何 MyBatis 注解</b>（领域层红线 R1/R3）。
 */
@Data
@Accessors(chain = true)
public class FeCrmReimbursement implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，序列化成字符串避免 JS 精度丢失 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 报销单号 */
    private String reimbursementNo;

    /** 申请人 id */
    private Long applicantId;

    /** 申请人姓名（冗余落库） */
    private String applicantName;

    /** 申请部门 id */
    private Long deptId;

    /** 报销总金额 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal amount;

    /** approving / approved / rejected / revoked / returned，见 FinanceApprovalStatusEnum */
    private String status;

    /** 申请时间 */
    private LocalDateTime applyTime;

    /** 审批通过时间 */
    private LocalDateTime approveTime;

    /** 关联审批单 id */
    private Long approvalId;

    /** 关联费用 id 列表（jsonb） */
    private List<String> expenseIds = new ArrayList<>();

    /** 备注 */
    private String remark;

    private String delFlag;

    private String tenantId;

    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer version;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
