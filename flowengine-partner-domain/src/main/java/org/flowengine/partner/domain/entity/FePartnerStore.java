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
 * 门店档案（契约 03 卷通用资源 store / 附录 A.47，真源 demo/business.ts Store）。
 * 20261116-chenweihua：owner 档独立归属。注意与专项 terminalStore（终端门店运营）是两个资源；
 * status 取值 open/closed/renovating（PartnerStoreOpenStatusEnum），与专项 active/closed/renovating 不同。
 */
@Data
@Accessors(chain = true)
public class FePartnerStore implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String dealer;

    private String name;

    private String city;

    /** 门店面积（㎡） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal area;

    /** 营业状态：open / closed / renovating */
    private String status;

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