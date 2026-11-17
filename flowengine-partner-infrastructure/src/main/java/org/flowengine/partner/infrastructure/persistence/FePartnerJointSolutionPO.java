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
 * fe_partner_joint_solution 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua：our_share/partner_share 比率 numeric(9,6)，amount 万元 numeric(18,2)。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_joint_solution")
public class FePartnerJointSolutionPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String solNo;
    private String title;
    private Long oppId;
    private Long partnerId;
    private String status;
    private BigDecimal ourShare;
    private BigDecimal partnerShare;
    private BigDecimal amount;
    private String submittedBy;
    private String reviewedBy;
    private String reviewNote;
    private LocalDate createdAt;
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