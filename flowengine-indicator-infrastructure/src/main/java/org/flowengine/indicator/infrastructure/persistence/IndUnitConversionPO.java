package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 20261115-chenweihua
 * 单位换算持久化对象（ind_unit_conversion）。from/to 是 SQL 敏感词，列名 from_unit/to_unit。
 */
@Data
@Accessors(chain = true)
@TableName("ind_unit_conversion")
public class IndUnitConversionPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String fromUnit;

    private String toUnit;

    private BigDecimal factor;

    private String levels;

    private String tenantId;
}