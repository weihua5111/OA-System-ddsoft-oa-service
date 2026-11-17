package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 20261116-chenweihua
 * 绩效记分卡持久化对象（fe_partner_scorecard，迁移 39）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 *
 * <p><b>weights/scores/prev_scores/logs 是 text 列</b>（契约 00 卷 §4：JSON 一律 text）——
 * 纯 String 承接，不挂任何 TypeHandler，JSON 文本原样落库。
 * scored_at/reviewed_at/published_at 是 date 列，用 LocalDate 落库（未发生为 NULL）。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_scorecard")
public class FePartnerScorecardPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long partnerId;

    private String period;

    private String prevPeriod;

    private String status;

    /** 五维权重 JSON */
    private String weights;

    /** 本期五维得分 JSON */
    private String scores;

    /** 上期五维得分 JSON */
    private String prevScores;

    private String scorer;

    private LocalDate scoredAt;

    private String scoreOpinion;

    /** 复核打回要清空复核三列；全局 updateStrategy=NOT_NULL 会省略 null 列，必须 ALWAYS（crm 同口径） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String reviewer;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate reviewedAt;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String reviewOpinion;

    private String publisher;

    private LocalDate publishedAt;

    private String publishOpinion;

    /** 流转留痕 ScorecardLog[] JSON */
    private String logs;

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
