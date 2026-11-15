package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 质量问题持久化对象（ind_quality_issue）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_quality_issue")
public class IndQualityIssuePO {

    @TableId(type = IdType.INPUT)
    private String id;

    private String indicatorId;

    private String indicatorName;

    private String unitId;

    private String unitName;

    private String nature;

    private String level;

    /** description 是 SQL 敏感词，已换名 */
    private String description;

    private String foundAt;

    private Integer days;

    private String status;

    private String delFlag;

    private String tenantId;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
