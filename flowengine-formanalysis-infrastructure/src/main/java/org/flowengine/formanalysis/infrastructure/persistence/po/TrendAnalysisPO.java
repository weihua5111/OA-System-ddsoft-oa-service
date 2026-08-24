package org.flowengine.formanalysis.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 趋势分析持久化对象
 * 
 * 20260417-陈伟华-表单分析模块：趋势分析数据库映射对象
 */
@Data
@TableName("fe_trend_analysis")
public class TrendAnalysisPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Integer formId;

    private String formName;

    private Integer indicatorId;

    private String indicatorName;

    private String timeDimension;

    private String analysisDimension;

    private LocalDateTime startTime;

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

    private Integer reportId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String remark;

    @TableLogic
    private Integer delFlag;
}