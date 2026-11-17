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
 * 伙伴参与度指标持久化对象（fe_partner_engagement_metric，迁移 26）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * 每伙伴每期间至多一条（部分唯一索引 uk_partner_engagement_period）。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_engagement_metric")
public class FePartnerEngagementMetricPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long partnerId;

    private String period;

    private Integer loginDays;

    private BigDecimal profileCompleteness;

    private BigDecimal trainingCompletion;

    private Integer assetDownload;

    private BigDecimal responseHours;

    private BigDecimal activeScore;

    private String level;

    private String remark;

    private String delFlag;

    private String tenantId;

    @Version
    private Integer version;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}
