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
 * 指标关系持久化对象（ind_relation）。业务码主键 varchar（REL-I01-1）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_relation")
public class IndRelationPO {

    @TableId(type = IdType.INPUT)
    private String id;

    private String indicatorId;

    private String relType;

    private String targetId;

    private String targetName;

    private BigDecimal weight;

    private String note;

    private String delFlag;

    private String tenantId;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}