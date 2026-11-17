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
import java.time.LocalDateTime;

/**
 * fe_partner_off_portal_deal 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua：submitted_at 为 varchar(10) 文本列。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_off_portal_deal")
public class FePartnerOffPortalDealPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String partnerName;
    private Long partnerId;
    private String contact;
    private String customer;
    private String opportunityId;
    private BigDecimal amount;
    private String source;
    private String submittedAt;
    private String status;
    private String attributionType;
    private BigDecimal attributionPercent;
    private String token;
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;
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
