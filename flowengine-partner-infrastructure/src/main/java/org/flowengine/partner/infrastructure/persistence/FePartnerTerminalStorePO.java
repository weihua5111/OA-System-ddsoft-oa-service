package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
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
 * fe_partner_terminal_store 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua：lines 为 JSON text 列。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_terminal_store")
public class FePartnerTerminalStorePO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String storeNo;
    private String name;
    private Long partnerId;
    private String region;
    private String city;
    private String type;
    private String status;
    private Integer coveredSkus;
    private Integer targetSkus;
    private String lines;
    private LocalDate openedAt;
    private LocalDate lastOrderAt;
    /** reopen 复业要清空闭店原因；全局 updateStrategy=NOT_NULL 会省略 null 列，必须 ALWAYS（crm 同口径） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String closeReason;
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