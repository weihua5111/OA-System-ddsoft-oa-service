package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 审批单命令对象。
 * 20261026-chenweihua：只承载业务列，审计列（createBy/createTime/updateBy/updateTime/
 * delFlag/tenantId/version）由服务端维护，前端提交一律忽略 —— 前端能改审计列的话，
 * 「谁在什么时候建的这条审批单」就成了可以被伪造的东西。
 *
 * <p><b>form_data 用 Object 承接</b>：前端按契约 §2.1 提交的是对象，
 * 但历史数据里也可能已是 JSON 文本。用 Object 承接后由应用层统一序列化，
 * 两种提交形态都能落库；写成 String 的话对象会在反序列化阶段直接报错。
 */
@Data
public class ApprovalCmd {

    /** 主键，修改时必填 */
    private Long id;

    /** 审批单号，留空由服务端按雪花 id 生成 */
    private String serialNo;

    /** 业务类型：order / payment / refund / reimbursement / leave / travel / loan / request / visit */
    private String bizType;

    /** 业务单据 id */
    private Long bizId;

    /** 业务单据名称（冗余列） */
    private String bizName;

    /** 业务金额 */
    private BigDecimal bizAmount;

    /** 申请人 */
    private Long applicantId;

    /** 申请人姓名（冗余列） */
    private String applicantName;

    /** 申请部门 */
    private Long deptId;

    /** 审批状态：approving / approved / rejected / revoked / returned */
    private String status;

    /** 当前审批人 */
    private Long currentApproverId;

    /** 当前审批人姓名（冗余列） */
    private String currentApproverName;

    /** 申请时间 */
    private LocalDateTime applyTime;

    /** 审批完成时间 */
    private LocalDateTime approveTime;

    /** 审批意见 */
    private String approveRemark;

    /** 业务表单快照（契约 §2.1 形状的对象，或 JSON 文本） */
    private Object formData;
}
