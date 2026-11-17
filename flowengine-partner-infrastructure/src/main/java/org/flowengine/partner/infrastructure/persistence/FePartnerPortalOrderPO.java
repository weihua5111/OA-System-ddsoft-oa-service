package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 20261116-chenweihua
 * 伙伴订单持久化对象（fe_partner_portal_order，迁移 43）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * 各 *_at 是 date 列（demo 日期粒度），用 LocalDate 落库；price 是「元/件」numeric(18,2)。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_portal_order")
public class FePartnerPortalOrderPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String orderNo;

    private Long partnerId;

    private String sku;

    private String product;

    private Integer qty;

    private BigDecimal price;

    private String status;

    private LocalDate createdAt;

    private LocalDate submittedAt;

    private LocalDate confirmedAt;

    private LocalDate shippedAt;

    private LocalDate receivedAt;

    private LocalDate cancelledAt;

    private String cancelReason;

    private String trackingNo;

    private Long inquiryId;

    private String note;

    private String remark;

    private String delFlag;

    private String tenantId;

    @Version
    private Integer version;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}