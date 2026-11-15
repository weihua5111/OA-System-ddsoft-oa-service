package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * fe_partner_order_change 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 *
 * <p>before/after 为 SQL 关键字，列名 before_val/after_val，字段 beforeVal/afterVal 承接。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_order_change")
public class FePartnerOrderChangePO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long poId;
    private String type;
    private String beforeVal;
    private String afterVal;
    private String reason;
    private String status;
    private String applicant;
    private LocalDate appliedAt;
    private String approver;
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
