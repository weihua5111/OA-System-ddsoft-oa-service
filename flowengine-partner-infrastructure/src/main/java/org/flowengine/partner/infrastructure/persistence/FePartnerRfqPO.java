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
 * fe_partner_rfq 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_rfq")
public class FePartnerRfqPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String rfqNo;
    private String title;
    private String category;
    private String items;
    private String status;
    private String strategy;
    private Integer invitedCount;
    private LocalDate deadline;
    private String createdAt;
    private String buyer;
    private BigDecimal estAmount;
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