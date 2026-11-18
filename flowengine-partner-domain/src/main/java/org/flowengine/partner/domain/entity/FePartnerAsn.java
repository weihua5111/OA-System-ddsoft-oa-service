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
 * 到货通知单 ASN（履约域，契约 02 §2.3 / 附录 A.100.3，真源 demo/fulfillment.ts Asn）。
 *
 * <p>完整专项形：items 为 JSON 数组 [{sku,qty,batch}]。通用桥接 /partner/delivery
 * 由本表投影简化形（asnNo/poNo/supplier/shipDate/eta/status/qty/batch）。
 * owner/dept 随所属订单继承。
 */
@Data
@Accessors(chain = true)
public class FePartnerAsn implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String asnNo;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long poId;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;
    /** 发运日期 yyyy-MM-dd */
    private String shipDate;
    /** 预计到货日期 yyyy-MM-dd */
    private String eta;
    /** 发运明细 JSON 数组 [{sku,qty,batch}] */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String items;
    /** in_transit/arrived/received/rejected */
    private String status;
    /** 实际收货数量 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal receivedQty;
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