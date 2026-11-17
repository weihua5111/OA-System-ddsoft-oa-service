package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 20261116-chenweihua
 * 伙伴 Kraljic 分层持久化对象（fe_partner_tier）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * 契约 updatedAt 字段由 Converter 映射 update_time 列，不另设列；remark 是分层调整原因留痕列。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_tier")
public class FePartnerTierPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long partnerId;

    private String roleType;

    private String quadrant;

    private String tierCode;

    private String tierName;

    /** 年度采购额（万元） */
    private BigDecimal spendAmount;

    /** 供应风险评分 0~100 */
    private Integer riskLevel;

    private String governanceLevel;

    private Integer reviewCycle;

    private String approvalLevel;

    private Integer paymentTerm;

    private Boolean qbrEnabled;

    private String owner;

    /** 分层调整原因留痕（内部列） */
    private String remark;

    private String delFlag;

    private String tenantId;

    @Version
    private Integer version;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    /** 契约 updatedAt 映射此列 */
    private LocalDateTime updateTime;
}
