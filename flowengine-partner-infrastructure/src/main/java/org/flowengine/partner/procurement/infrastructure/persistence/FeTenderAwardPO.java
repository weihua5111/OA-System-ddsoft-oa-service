package org.flowengine.partner.procurement.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 定标与公示持久化对象（fe_tender_award，迁移 58）。20261117-chenweihua：每标段一份；award_amount numeric(18,2)；
 * publicity_start/end date；objections text JSON 数组；handover text JSON 对象（可空）。
 * 可清空列（supplier_name、approved_*、notice_id、publicity_*、objections、handover）用 ALWAYS。附录未列 version。
 */
@Data
@Accessors(chain = true)
@TableName("fe_tender_award")
public class FeTenderAwardPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long projectId;
    private Long lotId;
    private Long winnerId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String supplierName;
    private BigDecimal awardAmount;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String approvedBy;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime approvedAt;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long noticeId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate publicityStart;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate publicityEnd;
    private String status;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String objections;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String handover;
    private String remark;
    private String delFlag;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}