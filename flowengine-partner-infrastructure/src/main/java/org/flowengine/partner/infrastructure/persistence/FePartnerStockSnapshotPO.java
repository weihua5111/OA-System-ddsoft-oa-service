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
 * fe_partner_stock_snapshot 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua：实体 value 映射 stock_value 列（避 SQL 关键字）。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_stock_snapshot")
public class FePartnerStockSnapshotPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long partnerId;
    private String period;
    private String sku;
    private String product;
    private Integer qty;
    private Integer agedDays;
    private BigDecimal stockValue;
    private String channelLevel;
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
