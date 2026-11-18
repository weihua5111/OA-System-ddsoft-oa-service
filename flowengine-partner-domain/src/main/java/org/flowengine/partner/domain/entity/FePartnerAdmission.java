package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 伙伴准入申请（契约 01 卷资源 admission，表 fe_partner_admission）。
 * 20261115-chenweihua：owner 档子资源 —— 归属借父伙伴 fe_partner 推导；
 * partnerId 可为空（邀请转正前的孤儿申请，仅超管可见/可操作）。
 *
 * <p>纯 POJO；对外字段以附录 A.4 为准
 * （id/admissionNo/partnerId/partnerName/roleType/source/status/submitDate/reviewBy/reviewTime/reviewOpinion/score）。
 * form_data / process_inst_id 是内部列（评分卡快照 / 审批预留 D1），不进对外 DTO。
 * 状态流转走 POST /partner/admission/review，通用 update 不碰 status。
 */
@Data
@Accessors(chain = true)
public class FePartnerAdmission implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 准入单号（服务端生成，部分唯一索引） */
    private String admissionNo;

    /** 关联伙伴 fe_partner.id（邀请转正前可为空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 伙伴名称（冗余展示） */
    private String partnerName;

    /** 申请角色：partner_role_type 枚举 */
    private String roleType;

    /** 来源：manual / import / invite / portal */
    private String source;

    /** admission_status 枚举：draft / submitted / approved / rejected / cancelled */
    private String status;

    /** 提交日期 yyyy-MM-dd */
    private String submitDate;

    /** 审核人姓名 */
    private String reviewBy;

    /** 审核时间 yyyy-MM-dd HH:mm:ss */
    private String reviewTime;

    /** 审核意见（驳回必填） */
    private String reviewOpinion;

    /** 准入评分（加权总分 0~100） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal score;

    /** 乐观锁版本号：新建置 1，修改必带 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    /** 准入表单/评分卡输入快照 JSON（内部列，X4 门禁用） */
    @JsonIgnore
    private String formData;

    /** 审批流程实例 id 预留（决策 D1：只预留不实现） */
    @JsonIgnore
    private String processInstId;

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