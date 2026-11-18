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
 * 生态认证（契约 05 卷 §5.2 opportunity 族子资源 / 附录 A.100.9，真源 demo/opportunity.ts EcoCert）。
 * 20261116-chenweihua：归属借父伙伴主档推导，无 ownerId/deptId 列；
 * 与桥接 FePartnerCertification 是两套形状，不复用。日期对外 yyyy-MM-dd 文本。
 */
@Data
@Accessors(chain = true)
public class FePartnerEcoCert implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 伙伴主档 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** cert_level：registered / certified / gold / strategic */
    private String level;

    /** cert_status：active / expired / suspended */
    private String status;

    /** 生效日期 yyyy-MM-dd */
    private String validFrom;

    /** 失效日期 yyyy-MM-dd */
    private String validTo;

    /** 认证人 */
    private String certifiedBy;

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
