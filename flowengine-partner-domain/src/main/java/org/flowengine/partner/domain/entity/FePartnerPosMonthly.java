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
 * 伙伴月度 POS 汇总（契约 03 卷 §3.3 / 附录 A.100.4，真源 demo/channel.ts PosMonthly）。
 * 20261116-chenweihua：month 为 YYYY-MM；(partner_id, month) 未删除行唯一。
 * 退货动作 upsert 当月 returns（无行则建 sellIn=0/sellOut=0 的行）。
 */
@Data
@Accessors(chain = true)
public class FePartnerPosMonthly implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 月份 YYYY-MM */
    private String month;

    /** 进货额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal sellIn;

    /** 动销额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal sellOut;

    /** 退货额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal returns;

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