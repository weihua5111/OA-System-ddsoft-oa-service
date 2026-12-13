package org.flowengine.pm.domain.repository;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.pm.domain.model.entity.PmRecycle;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/** pm_recycle 仓储端口（M4 pm P2b 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；pm_recycle 无 del_flag，口径与纯化前一致）。 */
public interface PmRecycleRepository {

    PmRecycle selectById(Long id);

    List<PmRecycle> selectByIds(List<Long> ids);

    /** 回收站分页：scopeProjectIds=null 不限范围（超管），否则 project_id IN；projectId 可选；deleted_at DESC */
    PageResult<PmRecycle> selectPageByProjectScope(int pageNum, int pageSize, Long projectId, Collection<Long> scopeProjectIds);

    /** 超期批次（自动清理作业）：deleted_at < cutoff */
    List<PmRecycle> selectDeletedBefore(LocalDateTime cutoff);

    int insert(PmRecycle entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmRecycle patch);

    List<PmRecycle> selectByProjectId(Long projectId);

    /**
     * 级联恢复：把指定表 ids 的 del_flag 由 '1' 回 '0'。
     * 常规 updateWithVersion/updateById 的 WHERE 强制 del_flag='0' 且 SET 不含 delFlag，
     * 无法命中已删行，故回收站恢复单列此方法。table 仅限级联白名单（实现内校验）。
     */
    int restoreRows(String table, List<Long> ids);

    /** 级联物理清理：DELETE 指定表 ids（立即清理，不可恢复）。table 仅限级联白名单 */
    int purgeRows(String table, List<Long> ids);

    /** 按项目物理清理无 del_flag 的流水表（活动流/每日快照）：仅清理不可恢复，白名单内校验表名 */
    int purgeByProject(String table, Long projectId);

    /** 批次行物理删除（pm_recycle 无 del_flag，恢复/清理后批次即消失） */
    int deleteByIds(List<Long> ids);
}
