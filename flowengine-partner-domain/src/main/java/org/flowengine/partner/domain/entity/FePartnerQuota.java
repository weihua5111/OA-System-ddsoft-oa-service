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
 * 提货配额（契约 04 卷通用资源 quota / 附录 A.58，真源 demo/quota.ts Quota，专项 X2）。
 * 20261116-chenweihua：公司档（无归属收敛）。updatedBy/updatedAt 为业务字段，
 * 映射 biz_updated_by/biz_updated_at（先例 FePartnerAuthorization），与审计列分离。
 */
@Data
@Accessors(chain = true)
public class FePartnerQuota implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 配额编号 QUA-{年}-{4位序号} */
    private String quotaNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 提货区域 */
    private String region;

    /** 提货产品线 */
    private String line;

    /** 期间 yyyy-MM */
    private String period;

    /** 配额上限（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal limitAmount;

    /** 已占用（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal usedAmount;

    /** partner_quota_status：active / frozen / expired / closed */
    private String status;

    /** 业务最后更新人（映射 biz_updated_by） */
    private String updatedBy;

    /** 业务最后更新日期 yyyy-MM-dd（映射 biz_updated_at） */
    private String updatedAt;

    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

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
