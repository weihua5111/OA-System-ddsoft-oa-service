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
 * 课程报名（契约 05 卷 §5.6 专项族 portal，表 fe_partner_portal_enrollment）。
 * 20261116-chenweihua：伙伴自助交易数据（partnerId 归属，列表按门户身份裁剪），不补业务种子。
 *
 * <p>纯 POJO；对外字段以附录 A.100.14 为准
 * （id/partnerId/courseId/status/progress/enrolledAt/completedAt/certNo/certValidTo）。
 * enrolledAt/completedAt/certValidTo 是日期粒度 yyyy-MM-dd，String 承接，PO date 列。
 *
 * <p>报名 → 学习推进每次 +25 → 满 100 自动结业颁证（certNo + certValidTo=结业日 +365 天）；
 * 报名超 90 天未完成即学习过期（推进时惰性判定置 expired）。
 */
@Data
@Accessors(chain = true)
public class FePartnerPortalEnrollment implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 伙伴主档 id（门户身份裁剪） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 课程目录 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long courseId;

    /** enrollment_status：enrolled/completed/expired */
    private String status;

    /** 学习进度 0–100 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer progress;

    /** 报名日期 yyyy-MM-dd */
    private String enrolledAt;

    /** 结业日期 yyyy-MM-dd */
    private String completedAt;

    /** 证书编号 CERT-{课程 code}-{年}-{雪花 id} */
    private String certNo;

    /** 证书有效期 yyyy-MM-dd */
    private String certValidTo;

    /** 乐观锁版本号 */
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
