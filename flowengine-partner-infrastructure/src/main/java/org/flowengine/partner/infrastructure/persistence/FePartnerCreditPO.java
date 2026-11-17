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
 * fe_partner_credit 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua：实体 limit 映射 credit_limit 列；partner_id 部分唯一
 * （del_flag='0' AND partner_id IS NOT NULL），一伙伴一行。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_credit")
public class FePartnerCreditPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long partnerId;
    private String dealer;
    private BigDecimal creditLimit;
    private BigDecimal used;
    private String terms;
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