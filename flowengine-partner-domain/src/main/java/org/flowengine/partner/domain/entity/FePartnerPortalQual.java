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
 * 门户资质（契约 05 卷 §5.6 专项族 portal，表 fe_partner_portal_qual）。
 * 20261116-chenweihua：伙伴自助数据（partnerId 归属，列表按门户身份裁剪），不补业务种子。
 *
 * <p>纯 POJO；对外字段以附录 A.100.14 为准
 * （id/partnerId/name/qualNo/validTo/status/submittedAt/fileName/reviewedBy/reviewNote）。
 * validTo/submittedAt 日期粒度 yyyy-MM-dd，String 承接，PO date 列。
 *
 * <p>提交（pending）→ 平台审核通过（approved）/ 驳回（rejected）；驳回重提回 pending 并清空 reviewNote。
 * reviewedBy/reviewNote 由平台审核侧落，门户自助只做 create/resubmit。
 */
@Data
@Accessors(chain = true)
public class FePartnerPortalQual implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 伙伴主档 id（门户身份裁剪） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 资质名称（同伙伴同名审核中不重复提交） */
    private String name;

    /** 证照编号 */
    private String qualNo;

    /** 资质有效期 yyyy-MM-dd（须晚于今天） */
    private String validTo;

    /** qual_status：pending/approved/rejected/expired */
    private String status;

    /** 提交日期 yyyy-MM-dd（重提刷新为当日） */
    private String submittedAt;

    /** 资质附件文件名（须上传） */
    private String fileName;

    /** 审核人（平台审核侧落） */
    private String reviewedBy;

    /** 审核意见（驳回重提清空） */
    private String reviewNote;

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