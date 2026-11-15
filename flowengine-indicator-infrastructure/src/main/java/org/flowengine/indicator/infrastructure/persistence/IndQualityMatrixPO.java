package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 质量矩阵持久化对象（ind_quality_matrix）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_quality_matrix")
public class IndQualityMatrixPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String indicatorId;

    private String indicatorName;

    private String unitId;

    private String unitName;

    /** 四性灯色 JSON */
    private String cellsJson;

    private String tenantId;

    private LocalDateTime updateTime;
}
