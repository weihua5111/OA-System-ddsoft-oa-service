package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.domain.common.JsonTextSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 询价单（寻源域，契约 02 §2.2 / 附录 A.100.1，真源 demo/sourcing.ts Rfq）。
 *
 * <p>完整专项形：items 为 JSON 数组（text 列承接，序列化用 {@link JsonTextSerializer}）。
 * 状态/策略枚举以前端 demo 真源为准（02 卷分卷 §2.6 与 demo 不一致，按 README
 * 「字段以附录 A 为准」裁决）。单据为独立 owner 档，owner/dept 用于范围收敛。
 */
@Data
@Accessors(chain = true)
public class FePartnerRfq implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String rfqNo;
    private String title;
    private String category;
    /** 询价明细 JSON 数组 [{id,product,sku,qty,unit,targetPrice}]，targetPrice 元/件 */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String items;
    /** draft/quoting/evaluating/awarded/cancelled/expired */
    private String status;
    /** single/dual/multi */
    private String strategy;
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer invitedCount;
    /** 报价截止日期 yyyy-MM-dd */
    private String deadline;
    /** 创建时间 yyyy-MM-dd HH:mm:ss */
    private String createdAt;
    private String buyer;
    /** 预估金额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal estAmount;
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