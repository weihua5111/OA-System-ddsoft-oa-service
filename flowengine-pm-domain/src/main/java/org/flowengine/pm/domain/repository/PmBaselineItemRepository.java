package org.flowengine.pm.domain.repository;

import org.flowengine.pm.domain.model.entity.PmBaselineItem;

import java.util.List;

/** pm_baseline_item 仓储端口（M4 pm P2b 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmBaselineItemRepository {

    PmBaselineItem selectById(Long id);

    List<PmBaselineItem> selectByIds(List<Long> ids);

    /** 基线全部快照行：baseline_id 等值 */
    List<PmBaselineItem> selectByBaselineId(Long baselineId);

    /** 基线批次 id 集（删除级联只取 id 列）：baseline_id IN */
    List<Long> selectIdsByBaselineIds(List<Long> baselineIds);

    /** 基线任务快照（预算对账只取三列）：baseline_id 等值 + object_type='task' */
    List<PmBaselineItem> selectTaskSnapshotsByBaselineId(Long baselineId);

    int insert(PmBaselineItem entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmBaselineItem patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmBaselineItem> selectByProjectId(Long projectId);
}
