package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 20261115-chenweihua
 * 月度序列持久化对象（ind_series_value）。一行 = 指标×组织×年×月 的三值
 * （ty 本年当期值，未出数为 NULL；ly 去年当期值；plan 本年月度计划）。
 * 内部行主键 bigint 雪花。
 */
@Data
@Accessors(chain = true)
@TableName("ind_series_value")
public class IndSeriesValuePO {

    @TableId(type = IdType.ASSIGN_ID)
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