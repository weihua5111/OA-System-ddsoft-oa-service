package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 20261115-chenweihua
 * 业务部门手工提示语持久化对象（ind_hint）。主键即 indicator_id（一指标一条，upsert）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_hint")
public class IndHintPO {

    @TableId(type = IdType.INPUT)
    private String indicatorId;

    private String text;

    private Long updatedBy;

    private LocalDateTime updatedAt;

    private String tenantId;
}