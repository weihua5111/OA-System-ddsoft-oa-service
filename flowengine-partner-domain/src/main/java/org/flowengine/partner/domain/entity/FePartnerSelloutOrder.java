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
 * 终端报单（sell-out 订单，契约 03 卷 §3.3 / 附录 A.100.4，真源 demo/channel.ts SelloutOrder）。
 * 20261116-chenweihua：状态机 pending→shipped→received→returned；
 * 退货把金额计入伙伴当月 POS returns（动销与退货率同源）。
 */
@Data
@Accessors(chain = true)
public class FePartnerSelloutOrder implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 订单号 SO{yyyyMMdd}{序号3位} */
    private String orderNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long storeId;

    private String sku;

    private String line;

    /** 数量 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal qty;

    /** 金额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal amount;

    /** 下单日期 yyyy-MM-dd */
    private String orderDate;

    /** partner_sellout_status 枚举：pending / shipped / received / returned */
    private String status;

    /** 退货原因（退货必填，动销口径可追溯） */
    private String returnReason;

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