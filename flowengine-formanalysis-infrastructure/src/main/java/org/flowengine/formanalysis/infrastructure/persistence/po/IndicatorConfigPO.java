package org.flowengine.formanalysis.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 指标配置持久化对象
 * 
 * 20260417-陈伟华-表单分析模块：指标配置数据库映射对象
 */
@Data
@TableName("fe_indicator_config")
public class IndicatorConfigPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Integer formId;

    private String formName;

    private String indicatorName;

    private String indicatorType;

    private String indicatorCode;

    private String description;

    private String formula;

    private String dataSourceField;

    private String aggregationType;

    private String timeGranularity;

    private Double warningThreshold;

    private String warningRule;

    private String notifyTypes;

    private String warningStatus;

    private Boolean isFollowed;

    private String followUserIds;

    private String permissionType;

    private String visibleDeptIds;

    private String visibleUserIds;

    private String chartConfig;

    private Integer sortOrder;

    private Integer status;

    private String categoryId;

    private String categoryName;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String remark;

    @TableLogic
    private Integer delFlag;
}