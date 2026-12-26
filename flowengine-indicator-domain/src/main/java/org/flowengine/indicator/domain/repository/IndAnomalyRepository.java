package org.flowengine.indicator.domain.repository;

import org.flowengine.indicator.domain.model.IndAnomalyAlertRef;
import org.flowengine.indicator.domain.model.IndAnomalySourceRow;

import java.util.Collection;
import java.util.List;

/**
 * 异常检测数据来源端口（ind_series_value / ind_alert_result）。
 * 端口签名不依赖框架类型（规范 §2 架构红线）；租户隔离由基础设施层 MyBatis-Plus 租户拦截器统一执行。
 */
public interface IndAnomalyRepository {

    /** 取指定指标集合、指定年度的全部来源行（不限组织与月份，检测内部按指标×组织分组） */
    List<IndAnomalySourceRow> findSeriesRows(Collection<String> indicatorIds, int statYear);

    /** 取所有来源行的最大统计年度；无数据时返回当前年 */
    int maxStatYear();

    /** 取指定指标集合、指定年度的告警结果（归因旁证） */
    List<IndAnomalyAlertRef> findAlertResults(Collection<String> indicatorIds, int statYear);
}
