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
 * 桥接销售订单（契约 03 卷通用资源 sellOrder / 附录 A.39，真源 demo/business.ts SellOrder）。
 * 20261116-chenweihua：date 映射 order_date 列（避开 SQL 保留字），yyyy-MM-dd。
 * 与专项终端报单（fe_partner_sellout_order）是两套形状，勿混用。owner 档独立归属。
 */
@Data
@Accessors(chain = true)
public class FePartnerSellOrder implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String orderNo;

    private String dealer;

    /** 金额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal amount;

    /** 订单日期 yyyy-MM-dd（映射 order_date） */
    private String date;

    /** partner_sell_order_status：pending / confirmed / shipped / received */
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