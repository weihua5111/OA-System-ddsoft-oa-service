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
 * fe_partner_store 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua：桥接门店档案，与专项 fe_partner_terminal_store 是两张表；
 * status 取值 open/closed/renovating。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_store")
public class FePartnerStorePO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String dealer;
    private String name;
    private String city;
    private BigDecimal area;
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