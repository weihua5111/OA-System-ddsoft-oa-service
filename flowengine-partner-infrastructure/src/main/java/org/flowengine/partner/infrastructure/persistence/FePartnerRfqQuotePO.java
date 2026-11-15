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
 * fe_partner_rfq_quote 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_rfq_quote")
public class FePartnerRfqQuotePO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long rfqId;
    private Long partnerId;
    private String quotedAt;
    private String lines;
    private BigDecimal taxRate;
    private Integer leadDays;
    private String paymentTerm;
    private LocalDate validUntil;
    private String status;
    private BigDecimal score;
    private String note;
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;
    private String delFlag;
    @Version
    private Integer version;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String remark;
}