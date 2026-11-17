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
 * fe_partner_quota_change_log 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua：只追加留痕，无 remark/归属列；occur_at 为 varchar(10)。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_quota_change_log")
public class FePartnerQuotaChangeLogPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long quotaId;
    private String changeType;
    private BigDecimal fromLimit;
    private BigDecimal toLimit;
    private String reason;
    private String operator;
    private String occurAt;
    private String delFlag;
    @Version
    private Integer version;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
