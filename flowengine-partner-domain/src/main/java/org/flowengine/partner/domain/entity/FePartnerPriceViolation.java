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
 * 价格稽查违规（契约 03 卷通用资源 priceViolation / 附录 A.41，真源 demo/business.ts PriceViolation）。
 * 20261116-chenweihua：owner 档独立归属。status 取值 open/appeal/penalized（PartnerViolationStatusEnum）。
 */
@Data
@Accessors(chain = true)
public class FePartnerPriceViolation implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String dealer;

    /** 违规类型（自由文本，如 低价窜货） */
    private String type;

    /** 涉及批次 */
    private String batch;

    /** 涉及区域 */
    private String region;

    /** 稽查状态：open / appeal / penalized */
    private String status;

    /** 处罚措施（缺省空串） */
    private String penalty;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    private String ownerName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    private String deptName;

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