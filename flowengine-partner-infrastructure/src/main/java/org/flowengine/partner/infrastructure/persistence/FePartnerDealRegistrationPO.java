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
 * fe_partner_deal_registration 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua：expectedDate/protectUntil 对外 yyyy-MM-dd 文本 ↔ date 列显式转换（A.44）。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_deal_registration")
public class FePartnerDealRegistrationPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String partner;
    private String customer;
    private String project;
    private BigDecimal amount;
    private LocalDate expectedDate;
    private LocalDate protectUntil;
    private String status;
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