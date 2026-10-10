package org.flowengine.okr.domain.repository;

import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrChangeLog;

import java.util.List;

/**
 * 变更留痕仓储。
 * 20261010-chenweihua：领域层端口。留痕只增不改，故无 update 方法。
 */
public interface FeOkrChangeLogRepository {

    /** 按目标查变更历史（按时间倒序） */
    List<FeOkrChangeLog> selectByTarget(String targetType, Long targetId);

    /** 查某周期的全部变更 */
    List<FeOkrChangeLog> selectByCycleId(Long cycleId);

    /** 分页查询 */
    PageResult<FeOkrChangeLog> selectPage(int pageNum, int pageSize, Long cycleId, String targetType,
                                           Long targetId, String action);

    /** 新增（留痕只写不改，无 update/delete） */
    Long insert(FeOkrChangeLog changeLog);
}
