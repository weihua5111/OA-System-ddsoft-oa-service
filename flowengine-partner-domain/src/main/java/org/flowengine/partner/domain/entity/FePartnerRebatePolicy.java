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
 * 返利政策（契约 04 卷通用资源 rebatePolicy / 附录 A.37，真源 demo/business.ts RebatePolicy）。
 * 20261116-chenweihua：公司档（无归属收敛）。tiers 为分层 JSON 文本列。
 */
@Data
@Accessors(chain = true)
public class FePartnerRebatePolicy implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String name;

    /** 政策类型自由文本（A.37 type:string，如 按额阶梯 / 达成率 / 单品） */
    private String type;

    /** 档位描述文本（A.37 tiers:string，如「≥500万返2% / ≥1000万返3%」） */
    private String tiers;

    /** 结算周期自由文本（季度 / 年度 / 月度） */
    private String period;

    /** partner_rebate_policy_status：draft / active */
    private String status;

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
