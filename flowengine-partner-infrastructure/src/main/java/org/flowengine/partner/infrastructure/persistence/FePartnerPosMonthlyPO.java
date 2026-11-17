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
 * fe_partner_pos_monthly 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua：month 为 varchar(7)（yyyy-MM），不做日期转换；
 * (partner_id, month) 部分唯一索引保证一伙伴一月一行。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_pos_monthly")
public class FePartnerPosMonthlyPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long partnerId;
    private String month;
    private BigDecimal sellIn;
    private BigDecimal sellOut;
    private BigDecimal returns;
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