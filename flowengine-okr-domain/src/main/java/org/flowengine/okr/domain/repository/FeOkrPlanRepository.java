package org.flowengine.okr.domain.repository;

import org.flowengine.okr.domain.entity.FeOkrPlan;

import java.util.Collection;
import java.util.List;

/**
 * OKR 计划仓储。
 *
 * <p>开发时间：2026-11-10 作者：chenweihua
 *
 * <p>只提供树与列表真正用到的读方法。特别是 {@link #listByKrIds(Collection)}——
 * 一次拉整棵 OKR 树时必须按 KR 批量取计划，逐条取会把 5 条 SQL 打成几百条。
 */
public interface FeOkrPlanRepository {

    /** 新增，返回主键 */
    Long save(FeOkrPlan plan);

    /** 按主键全字段更新（含乐观锁 version） */
    int update(FeOkrPlan plan);

    FeOkrPlan findById(Long id);

    /** 某 KR 下的计划，按 sort_order、id 升序 */
    List<FeOkrPlan> listByKrId(Long krId);

    /** 多个 KR 下的计划（树聚合专用，调用方自行按 krId 分组） */
    List<FeOkrPlan> listByKrIds(Collection<Long> krIds);

    /** 逻辑删除 */
    int removeById(Long id);

    /** 某 KR 下未删除的计划数：打卡时用来判断「该 KR 是否已经上了计划层」 */
    int countByKrId(Long krId);
}
