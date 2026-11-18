package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.domain.common.JsonTextSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 统一审批待办（契约 05 卷 §5.9 专项族 workflow，表 fe_partner_approval_task，迁移 53）。
 * 20261116-chenweihua：种子 20 条 ap01–ap20（id 9261–9280），运行期 handle（approve/reject/delegate/withdraw）。
 *
 * <p>纯 POJO；对外字段以附录 A.100.20 为准
 * （id/bizNo/source/partnerId/title/amount/submitter/submittedAt/currentNode/status/delegateTo?/trail[]）。
 * 附录未列 version ⇒ 无 version 字段、PO 无 @Version、update 不做乐观锁。
 * submittedAt 日期粒度 yyyy-MM-dd，String 承接，PO date 列；amount 万元 BigDecimal（无金额单据 0）。
 * trail 对象数组 JSON text，String 承接 + JsonTextSerializer 出参为数组。
 *
 * <p>slaResult（normal/due/overdue）为后端派生 transient 字段：附录无此列，PO 无列、converter 不映射，
 * 服务转换后按 PartnerWorkflowSla 设置；列表按 SLA 权重内存排序+分页（零裸 SQL）。
 */
@Data
@Accessors(chain = true)
public class FePartnerApprovalTask implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 业务单号（各域原单号） */
    private String bizNo;

    /** approval_source：admission/sourcing/purchase_order/price_protection/incentive/tier/exit/contract */
    private String source;

    /** 关联伙伴主档 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 审批标题 */
    private String title;

    /** 金额（万元），无金额单据为 0 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal amount;

    /** 提交人（审批人不得与之相同；仅提交人可撤回） */
    private String submitter;

    /** 提交日期 yyyy-MM-dd */
    private String submittedAt;

    /** 当前处理岗位 */
    private String currentNode;

    /** approval_status：pending/in_progress/approved/rejected/delegated/withdrawn */
    private String status;

    /** 转办对象（可空） */
    private String delegateTo;

    /** 审批轨迹 JSON 数组（只追加），元素形状见 FePartnerApprovalTrail */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String trail;

    /** SLA 判定结果（后端派生 transient，无库列）：normal/due/overdue */
    private String slaResult;

    @JsonIgnore
    private String remark;

    @JsonIgnore
    private String delFlag;

    @JsonIgnore
    private String tenantId;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}