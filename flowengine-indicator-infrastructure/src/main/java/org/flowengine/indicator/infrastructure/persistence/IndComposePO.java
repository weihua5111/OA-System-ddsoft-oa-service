package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 20261115-chenweihua
 * 构成持久化对象（ind_compose）。一行 = 一个构成项；ratio 存百分比（52 表示 52%），
 * value 读时按累计×ratio/100 现算不存库。
 */
@Data
@Accessors(chain = true)
@TableName("ind_compose")
public class IndComposePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String indicatorId;

    private String composeType;

    private String note;

    private String itemName;

    private BigDecimal ratio;

    private Integer sortNo;

    private String tenantId;
}