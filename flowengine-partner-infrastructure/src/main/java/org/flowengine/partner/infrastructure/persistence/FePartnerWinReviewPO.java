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
 * fe_partner_win_review 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua：子资源无 owner_id/dept_id 列，归属借父商机；amount 为商机金额快照。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_win_review")
public class FePartnerWinReviewPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long oppId;
    private String result;
    private BigDecimal amount;
    private String reason;
    private String lessons;
    private String reviewer;
    private LocalDate createdAt;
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