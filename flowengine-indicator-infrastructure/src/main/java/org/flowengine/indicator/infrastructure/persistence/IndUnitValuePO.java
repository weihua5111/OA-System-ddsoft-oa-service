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
 * 单位口径聚合持久化对象（ind_unit_value）。cur/cum/cumLast/planCum 由采集链路刷新，
 * units 端点直接消费，不再演示态哈希抖动。
 */
@Data
@Accessors(chain = true)
@TableName("ind_unit_value")
public class IndUnitValuePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String indicatorId;

    private String orgId;

    private BigDecimal curValue;

    private BigDecimal cumValue;

    private BigDecimal cumLast;

    private BigDecimal planCum;

    private String tenantId;

    private LocalDateTime updateTime;
}