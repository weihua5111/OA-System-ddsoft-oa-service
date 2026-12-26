package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 指标时序值映射，供异常检测与归因的确定性计算。 */
@Data
@TableName("ind_series_value")
public class IndSeriesValue implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private String indicatorId;
    private String orgId;
    private Integer statYear;
    private Integer monthNo;
    private BigDecimal tyValue;
    private BigDecimal lyValue;
    private BigDecimal planValue;
    private String tenantId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
