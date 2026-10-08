package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * BI 大屏指标 / 图表配置。
 * 20261007-chenweihua：P5，对应功能方案 §8.3.34 与表 fe_rsv_bi_metric。
 * metricKey 由代码侧 metric registry 注册，新增指标只加配置不改表；params 为 jsonb String。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_bi_metric")
public class FeRsvBiMetric implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long panelId;

    /** 预置指标编码（registry 注册） */
    private String metricKey;

    /** KPI / GAUGE / BAR / LINE / PIE / RANK / TABLE */
    private String metricType;
    private String title;

    /** 查询参数 JSON（时间范围、维度、过滤） */
    private String params;
    private Integer sort;
    private String status;

    private String delFlag;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
