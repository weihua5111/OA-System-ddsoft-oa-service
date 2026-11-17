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
 * fe_partner_marketing_campaign 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua：start_date/end_date 为 date 列；owner 为业务负责人列（与 owner_id 并存）。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_marketing_campaign")
public class FePartnerMarketingCampaignPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String name;
    private Long partnerId;
    private String type;
    private BigDecimal budget;
    private BigDecimal usedAmount;
    private String status;
    private LocalDate startDate;
    private LocalDate endDate;
    private Integer leads;
    private BigDecimal conversion;
    private String owner;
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
