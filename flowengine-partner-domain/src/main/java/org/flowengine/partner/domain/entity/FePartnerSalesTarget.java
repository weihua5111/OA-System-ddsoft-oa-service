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
 * 销售目标（契约 03 卷通用资源 target / 附录 A.34，真源 demo/business.ts Target）。
 * 20261116-chenweihua：demo 行无 partnerId，但契约 achievement 端点按 partnerId 过滤，
 * 补可空 partnerId 持久化字段（附录形状之外的最小增量，实现状态节注明）。
 * 达成率＝sum(achieved)/sum(target)，比率 0–1，后端算。owner 档独立归属。
 */
@Data
@Accessors(chain = true)
public class FePartnerSalesTarget implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 关联伙伴 id（可空；achievement 端点按此过滤） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    private String dealer;

    /** 期间（年/季，如 2026 Q4） */
    private String period;

    /** 目标额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal target;

    /** 已达成额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal achieved;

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