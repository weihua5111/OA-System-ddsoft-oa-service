package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmRecycle;

import java.util.List;

/** pm_recycle 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmRecycleRepository {

    PmRecycle selectById(Long id);

    List<PmRecycle> selectByIds(List<Long> ids);

    List<PmRecycle> selectList(LambdaQueryWrapper<PmRecycle> wrapper);

    IPage<PmRecycle> selectPage(IPage<PmRecycle> page, LambdaQueryWrapper<PmRecycle> wrapper);

    long selectCount(LambdaQueryWrapper<PmRecycle> wrapper);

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
