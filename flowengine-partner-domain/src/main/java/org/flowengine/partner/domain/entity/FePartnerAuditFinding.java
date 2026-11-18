package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 审核发现项（契约 05 卷 §5.7 专项族 audit，表 fe_partner_audit_finding）。
 * 20261116-chenweihua：运行期产生，不补业务种子；partnerId 借父审核派生。
 *
 * <p>纯 POJO；对外字段以附录 A.100.16 为准
 * （id/findingNo/auditId/partnerId/severity/category/description/status/owner/openedAt/dueDate/
 * rectifyNote/verifier/verifiedAt/closedAt）。日期粒度 yyyy-MM-dd，String 承接，PO date 列。
 *
 * <p>open 待整改 →（rectify）rectifying 整改中 →（verify pass）verified 已验证 →（close）closed 已关闭；
 * 验证未通过（verify fail）退回 open 并清空 rectifyNote。整改期限 dueDate = openedAt + RECTIFY_DAYS[severity]。
 * 验证人不得与整改责任人 owner 相同（不相容职务分离）。
 */
@Data
@Accessors(chain = true)
public class FePartnerAuditFinding implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 发现项编号 FND-年份-完整雪花 */
    private String findingNo;

    /** 所属审核计划 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long auditId;

    /** 伙伴主档 id（取自所属审核） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** finding_severity：major/minor/observation（决定整改时限 30/60/90 天） */
    private String severity;

    /** finding_category：quality/process/compliance/safety/environment */
    private String category;

    /** 发现项描述 */
    private String description;

    /** finding_status：open/rectifying/verified/closed */
    private String status;

    /** 整改责任人（验证人不得与之相同） */
    private String owner;

    /** 登记日期 yyyy-MM-dd */
    private String openedAt;

    /** 整改期限 yyyy-MM-dd（openedAt + 时限，后端算） */
    private String dueDate;

    /** 整改措施说明（验证未通过退回整改清空） */
    private String rectifyNote;

    /** 验证人（验证通过落） */
    private String verifier;

    /** 验证日期 yyyy-MM-dd */
    private String verifiedAt;

    /** 关闭日期 yyyy-MM-dd */
    private String closedAt;

    /** 乐观锁版本号：新建置 1，修改必带 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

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