package org.flowengine.okr.domain.repository;

import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrBlocker;

import java.util.Collection;
import java.util.List;

/**
 * 阻塞项仓储。
 * 20261010-chenweihua：领域层端口。
 */
public interface FeOkrBlockerRepository {

    /** 按主键查 */
    FeOkrBlocker selectById(Long id);

    /** 查某 KR 的阻塞项 */
    List<FeOkrBlocker> selectByKeyResultId(Long keyResultId);

    /** 批量查多个 KR 的阻塞项 */
    List<FeOkrBlocker> selectByKeyResultIds(Collection<Long> keyResultIds);

    /** 查某周期未了结的阻塞项（风险看板；只看 open/resolving） */
    List<FeOkrBlocker> selectOpenByCycle(Long cycleId, Long deptId);

    /** 分页查询 */
    PageResult<FeOkrBlocker> selectPage(int pageNum, int pageSize, Long cycleId, Long keyResultId,
                                         String status, String severity);

    /** 新增，返回主键 */
    Long insert(FeOkrBlocker blocker);

    /** 整行更新 */
    int update(FeOkrBlocker blocker);

    /** 逻辑删除 */
    int deleteById(Long id);
}
