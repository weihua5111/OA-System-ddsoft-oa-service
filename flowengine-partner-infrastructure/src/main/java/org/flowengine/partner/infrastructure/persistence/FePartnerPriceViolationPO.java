package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * fe_partner_price_violation 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua：status 取值 open/appeal/penalized；penalty 缺省空串。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_price_violation")
public class FePartnerPriceViolationPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String dealer;
    private String type;
    private String batch;
    private String region;
    private String status;
    private String penalty;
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