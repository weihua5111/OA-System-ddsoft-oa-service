package org.flowengine.formanalysis.domain.model.aggregate;

import lombok.Builder;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 趋势分析聚合根
 * 
 * 20260417-陈伟华-表单分析模块：趋势分析聚合根
 * 支持日报、周报、月报、年报等多时间维度的趋势分析
 */
@Data
@Builder
public class TrendAnalysis {

    private Long id;

    private Integer formId;

    private String formName;

    private Integer indicatorId;

    private String indicatorName;

    /**
     * 时间维度: day/week/month/year
     */
    private String timeDimension;

    /**
     * 分析维度: person/dept/form
     */
    private String analysisDimension;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    private String dataSource;

    private Integer dataCount;

    private Double totalValue;

    private Double avgValue;

    private Double maxValue;

    private Double minValue;

    private Double growthRate;

    private Double chainRate;

    private String chartConfig;

    private Integer followCount;

    private Integer viewCount;

    /**
     * 关注用户ID列表(逗号分隔)
     */
    private String followUserIds;

    private Integer reportId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String remark;

    /**
     * 计算环比增长率
     */
    public Double calculateChainRate(Double previousValue) {
        if (previousValue == null || previousValue == 0) {
            return 0.0;
        }
        return (this.totalValue - previousValue) / previousValue * 100;
    }

    /**
     * 计算同比增长率
     */
    public Double calculateGrowthRate(Double lastYearValue) {
        if (lastYearValue == null || lastYearValue == 0) {
            return 0.0;
        }
        return (this.totalValue - lastYearValue) / lastYearValue * 100;
    }

    /**
     * 判断是否异常
     */
    public boolean isAnomaly(Double threshold) {
        if (threshold == null) {
            return false;
        }
        return Math.abs(this.growthRate) > threshold;
    }
}