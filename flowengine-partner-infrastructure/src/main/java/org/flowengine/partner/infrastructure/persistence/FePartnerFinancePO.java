package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 20261116-chenweihua
 * 伙伴财务快照持久化对象（fe_partner_finance，迁移 54）。
 * partner_id 即主键（自然键，IdType.INPUT 由种子/上游提供，非雪花）；附录 A.100.23 未列 version ⇒ 无 @Version。
 * 只存原始财务字段；debtRatio/profitMargin/level/score/issues/advice 派生列不落库（服务层内存计算）。零 XML、零裸 SQL。
 * report_date 是 date 列（demo 日期粒度 yyyy-MM-dd），用 LocalDate 落库；金额 numeric(18,2) → BigDecimal。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_finance")
public class FePartnerFinancePO {

    @TableId(value = "partner_id", type = IdType.INPUT)
    private Long partnerId;

    private String period;

    private BigDecimal totalAssets;

    private BigDecimal totalLiabilities;

    private BigDecimal operatingCashFlow;

    private BigDecimal revenue;

    private BigDecimal netProfit;

    private String auditOpinion;

    private String auditor;

    private LocalDate reportDate;

    private String remark;

    private String delFlag;

    private String tenantId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}