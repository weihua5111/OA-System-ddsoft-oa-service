package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * fe_partner_price_item 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua：biz_updated_by/biz_updated_at 是业务列，与审计列 update_by/update_time 不同；
 * sku 部分唯一索引（del_flag='0'）。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_price_item")
public class FePartnerPriceItemPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String sku;
    private String product;
    private String category;
    private BigDecimal standardPrice;
    private BigDecimal channelPrice;
    private BigDecimal authPrice;
    private BigDecimal promoPrice;
    private LocalDate promoStart;
    private LocalDate promoEnd;
    private LocalDate effectiveFrom;
    private LocalDate effectiveTo;
    private String status;
    private Long policyId;
    private String bizUpdatedBy;
    private String bizUpdatedAt;
    private String remark;
    private String delFlag;
    @Version
    private Integer version;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}