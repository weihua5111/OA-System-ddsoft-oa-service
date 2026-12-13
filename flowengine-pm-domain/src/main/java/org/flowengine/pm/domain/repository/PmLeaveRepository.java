package org.flowengine.pm.domain.repository;

import java.time.LocalDate;
import java.util.Collection;
import org.flowengine.pm.domain.model.entity.PmLeave;

import java.util.List;

/** pm_leave 仓储端口（M4 pm P1 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmLeaveRepository {

    PmLeave selectById(Long id);

    List<PmLeave> selectByIds(List<Long> ids);

    /** 请假清单：userId 等值 / allowedUserIds 收敛 / 日期区间均可选，leave_date ASC（口径与纯化前逐条件一致） */
    List<PmLeave> selectByCondition(Long userId, Collection<Long> allowedUserIds, LocalDate from, LocalDate to);

    /** 按成员清单 + 日期区间查（负载归集用，from/to 必传，无排序） */
    List<PmLeave> selectByUserIdsAndDateRange(Collection<Long> userIds, LocalDate from, LocalDate to);

    /** 按 成员+请假日期 计数（当日判重） */
    long countByUserIdAndLeaveDate(Long userId, LocalDate leaveDate);

    int insert(PmLeave entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmLeave patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);
}
