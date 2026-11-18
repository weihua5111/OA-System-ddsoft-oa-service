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
 * 采购订单（履约域，契约 02 §2.3 / 附录 A.100.3，真源 demo/fulfillment.ts PurchaseOrder）。
 *
 * <p>完整专项形：items 为 JSON 数组（text 列承接，序列化用 {@link JsonTextSerializer}）。
 * 状态枚举以前端 demo 真源为准。订单为独立 owner 档，owner/dept 用于范围收敛；
 * 里程碑/ASN/质检/变更的 owner/dept 随本单继承。
 */
@Data
@Accessors(chain = true)
public class FePartnerPurchaseOrder implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String poNo;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;
    /** 关联寻源单 fe_partner_rfq.id；直接下单留空 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long rfqId;
    /** 订单行 JSON 数组 [{product,sku,qty,unitPrice,amount}]，unitPrice 元/件、amount 万元 */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String items;
    /** draft/confirmed/producing/shipped/partial_received/received/closed/cancelled */
    private String status;
    /** 下单日期 yyyy-MM-dd */
    private String orderDate;
    /** 承诺交期 yyyy-MM-dd */
    private String promisedDate;
    /** 实际收货日期 yyyy-MM-dd */
    private String receivedDate;
    private String buyer;
    /** 订单总额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal totalAmount;
    private String deliveryAddress;
    /** 变更申请次数 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer changeCount;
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