package org.flowengine.pm.domain.repository;

import org.flowengine.pm.domain.model.entity.PmDailySnapshot;

import java.time.LocalDate;
import java.util.List;

/** pm_daily_snapshot 仓储端口（M4 pm P2 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；实体无 delFlag，口径与纯化前一致）。 */
public interface PmDailySnapshotRepository {

    PmDailySnapshot selectById(Long id);

    List<PmDailySnapshot> selectByIds(List<Long> ids);

    /** 项目累计趋势（iteration_id=0）：from/to 为 null 时该侧不加界，snapshot_date ASC */
    List<PmDailySnapshot> selectProjectTrend(Long projectId, LocalDate from, LocalDate to);

    /** 项目累计趋势严格区间（iteration_id=0）：ge/le 无条件追加（null 界保持原 SQL 语义），snapshot_date ASC */
    List<PmDailySnapshot> selectProjectTrendStrictRange(Long projectId, LocalDate from, LocalDate to);

    /** 迭代燃尽历史：只取 snapshot_date/remaining_hours/remaining_points 三列，iteration_id 等值，snapshot_date ASC */
    List<PmDailySnapshot> selectBurnColumnsByIterationId(Long iterationId);

    /** 快照判重计数：project_id + snapshot_date + iteration_id 三条件 */
    long countByProjectIdAndSnapshotDateAndIterationId(Long projectId, LocalDate snapshotDate, Long iterationId);

    int insert(PmDailySnapshot entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmDailySnapshot patch);

    List<PmDailySnapshot> selectByProjectId(Long projectId);
}
