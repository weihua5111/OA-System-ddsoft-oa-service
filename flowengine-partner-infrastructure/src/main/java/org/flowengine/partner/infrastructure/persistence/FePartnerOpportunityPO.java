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
 * fe_partner_opportunity 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua：owner 为我方负责人文本列（与归属 owner_id 并存）；日期列 date。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_opportunity")
public class FePartnerOpportunityPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String oppNo;
    private String title;
    private Long partnerId;
    private String customerName;
    private String region;
    private String line;
    private BigDecimal expectedAmount;
    private String stage;
    private String source;
    private String owner;
    private LocalDate createdAt;
    private LocalDate expectedCloseAt;
    private String closeNote;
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