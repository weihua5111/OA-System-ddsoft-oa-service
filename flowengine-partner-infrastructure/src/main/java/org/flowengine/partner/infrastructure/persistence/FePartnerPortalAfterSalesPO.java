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
 * 门户售后持久化对象（fe_partner_portal_after_sales，迁移 V20261209_01）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * created_at / handled_at 是 date 列（demo 日期粒度），用 LocalDate 落库；amount 是「元」numeric(18,2)。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_portal_after_sales")
public class FePartnerPortalAfterSalesPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String asNo;

    private Long partnerId;

    private Long orderId;

    private String orderNo;

    private String sku;

    private String product;

    private String type;

    private Integer qty;

    private BigDecimal amount;

    private String reason;

    private String status;

    private LocalDate createdAt;

    private LocalDate handledAt;

    private String reply;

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
