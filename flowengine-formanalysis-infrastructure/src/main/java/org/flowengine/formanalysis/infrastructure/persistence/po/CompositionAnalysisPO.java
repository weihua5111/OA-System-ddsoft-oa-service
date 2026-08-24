package org.flowengine.formanalysis.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 组成分析持久化对象
 * 
 * 20260417-陈伟华-表单分析模块：组成分析数据库映射对象
 */
@Data
@TableName("fe_composition_analysis")
public class CompositionAnalysisPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Integer formId;

    private String formName;

    private Integer reportId;

    private String analysisField;

    private String analysisDimension;

    private String chartType;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private String filterConditions;

    private String groupData;

    private Integer totalCount;

    private Integer groupCount;

    private String maxGroup;

    private Double maxGroupPercentage;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String remark;

    @TableLogic
    private Integer delFlag;
}