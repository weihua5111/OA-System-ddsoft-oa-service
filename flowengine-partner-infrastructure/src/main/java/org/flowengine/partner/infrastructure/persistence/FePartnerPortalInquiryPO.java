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
 * 门户询价持久化对象（fe_partner_portal_inquiry，迁移 43）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * created_at/quoted_at/quote_valid_to 是 date 列（demo 日期粒度），用 LocalDate 落库。
 * target_price/quoted_price 是「元/件」numeric(18,2)，用 BigDecimal 落库。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_portal_inquiry")
public class FePartnerPortalInquiryPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String inqNo;

    private Long partnerId;

    private String sku;

    private String product;

    private Integer qty;

    private BigDecimal targetPrice;

    private String note;

    private String status;

    private LocalDate createdAt;

    private BigDecimal quotedPrice;

    private LocalDate quotedAt;

    private LocalDate quoteValidTo;

    private String quoteNote;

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