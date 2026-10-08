package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 统计快照（BI 数据源 + 部门日统计，一表两用）。
 * 20261007-chenweihua：P5，对应功能方案 §8.2.32 与表 fe_rsv_stat_snapshot。
 *
 * <p>metricValue 为 jsonb，声明为 String 承接；值为 {"v": 数值, "dims": 维度明细}
 * 结构，BI 端只读 v，导出端可展开 dims。
 *
 * <p>dept/scene/service 为 0 表示「全量」聚合行，BI 大屏默认读全量行，
 * 部门导出按 dept_id 过滤——一张表两种口径靠唯一索引
 * (snapshot_date, period, dept_id, scene_id, service_id, metric_key) 保证不重不漏。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_stat_snapshot")
public class FeRsvStatSnapshot implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private LocalDate snapshotDate;

    /** hourly / daily */
    private String period;

    private Long deptId;
    private Long sceneId;
    private Long serviceId;

    /** 形态快照（booking/signup/workorder/repair/onsite） */
    private String bizForm;

    /** 指标编码：book_count / done_count / cancel_rate / noshow_rate / avg_score / avg_duration / util_rate */
    private String metricKey;

    /** 指标值 JSON：{"v":123,"dims":{...}} */
    private String metricValue;
    private LocalDateTime refreshTime;
}
