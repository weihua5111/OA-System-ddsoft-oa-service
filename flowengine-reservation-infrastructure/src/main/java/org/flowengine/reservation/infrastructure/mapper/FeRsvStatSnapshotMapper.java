package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.reservation.infrastructure.persistence.FeRsvStatSnapshotPO;
import org.flowengine.reservation.domain.entity.FeRsvStatSnapshot;

/**
 * 统计快照 Mapper。
 *
 * <p><b>为何保留 XML（规范 §5.7「零 XML」的显式例外）</b>：upsert 语义由
 * {@code ON CONFLICT (snapshot_date, period, dept_id, scene_id, service_id, metric_key) DO UPDATE}
 * 承担——冲突时只刷 metric_value 与 refresh_time、不动维度，使快照任务幂等重跑安全。
 * {@code LambdaQueryWrapper} 表达不了 {@code ON CONFLICT}；MP 的 {@code saveOrUpdate}
 * 是「先查再插/改」，非原子 upsert，并发重跑会撞唯一键。故保留 XML。
 *
 * <p>metric_value 是 jsonb 列：本语句的 {@code ::jsonb} cast 仍需保留——
 * 走 XML 时 MyBatis 不会套用 PO 上的 {@code JsonbTypeHandler}，必须显式 cast。
 */
@Mapper
public interface FeRsvStatSnapshotMapper extends BaseMapper<FeRsvStatSnapshotPO> {

    void upsert(@Param("s") FeRsvStatSnapshot snapshotAware);
}
