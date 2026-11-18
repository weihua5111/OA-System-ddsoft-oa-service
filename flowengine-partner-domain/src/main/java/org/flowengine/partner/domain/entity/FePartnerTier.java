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
 * 伙伴 Kraljic 分层与治理策略（契约 01 卷资源 partnerTier，表 fe_partner_tier）。
 * 20261116-chenweihua：owner 档子资源 —— 本表无 owner_id/dept_id 列，归属借父伙伴 fe_partner 推导。
 *
 * <p>纯 POJO；对外字段以附录 A 的 partnerTier 条目为准
 * （id/partnerId/roleType/quadrant/tierCode/tierName/spendAmount/riskLevel/governanceLevel/
 * reviewCycle/approvalLevel/paymentTerm/qbrEnabled/owner/updatedAt）。
 *
 * <p><b>updatedAt 映射 update_time 列</b>（迁移 10 口径，不另设列）；
 * remark 是内部留痕列（分层调整原因落这里），不进对外 DTO。
 * 分层调整走 POST /partner/partnerTier/update（reason 必填、quadrant 触发政策字段重算）。
 */
@Data
@Accessors(chain = true)
public class FePartnerTier implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 角色维度：partner_role_type 枚举 */
    private String roleType;

    /** Kraljic 象限：strategic / leverage / bottleneck / routine */
    private String quadrant;

    /** 分层编码（T1~T4，随象限政策重算） */
    private String tierCode;

    /** 分层名称（随象限政策重算） */
    private String tierName;

    /** 年度采购额（万元），分层主轴之一 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal spendAmount;

    /** 供应风险评分 0~100，越高越危险，分层主轴之二 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer riskLevel;

    /** 治理强度：L1 事务化 / L2 常规 / L3 优选 / L4 战略 */
    private String governanceLevel;

    /** 复审周期（月） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer reviewCycle;

    /** 审批层级 */
    private String approvalLevel;

    /** 付款账期（天） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer paymentTerm;

    /** 是否纳入 QBR */
    private Boolean qbrEnabled;

    /** 分层负责人姓名 */
    private String owner;

    /** 更新时间 yyyy-MM-dd（映射 update_time 列） */
    private String updatedAt;

    /** 乐观锁版本号：新建置 1，修改必带 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    /** 分层调整原因留痕（内部列，不进对外 DTO） */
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