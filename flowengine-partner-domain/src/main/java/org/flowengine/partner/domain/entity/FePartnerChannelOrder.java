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
 * 渠道订单（契约 03 卷 §3.2 / 附录 A.100.5，真源 demo/authorization.ts ChannelOrder）。
 * 20261116-chenweihua：authId 为下单所依据的授权（可空＝无授权下单的历史越权样本）；
 * settleStatus open＝未结清（占用额度）/ settled＝已结清（释放额度）。
 * 契约未提供渠道订单台账 list 端点，本实体只经下单/结清动作与额度派生使用。
 */
@Data
@Accessors(chain = true)
public class FePartnerChannelOrder implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 订单号 CO{yyyyMMdd}{序号3位} */
    private String orderNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 下单所依据的授权 id；null＝无授权下单（越权） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long authId;

    private String region;

    private String line;

    /** 订单金额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal amount;

    /** 下单日期 yyyy-MM-dd */
    private String orderDate;

    /** partner_settle_status：open / settled */
    private String settleStatus;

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