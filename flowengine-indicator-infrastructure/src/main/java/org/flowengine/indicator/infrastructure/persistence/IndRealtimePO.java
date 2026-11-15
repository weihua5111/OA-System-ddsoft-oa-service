package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 实时值持久化对象（ind_realtime）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_realtime")
public class IndRealtimePO {

    @TableId(type = IdType.INPUT)
    private String id;

    private String name;

    private String unit;

    private BigDecimal value;

    private BigDecimal yoy;

    /** 24 点序列 JSON */
    private String curveJson;

    private LocalDateTime updatedAt;

    private String tenantId;
}
