package org.flowengine.okr.domain.repository;

import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrCheckin;

import java.util.Collection;
import java.util.List;

/**
 * 打卡仓储。
 * 20261010-chenweihua：领域层端口。
 */
public interface FeOkrCheckinRepository {

    /** 按主键查 */
    FeOkrCheckin selectById(Long id);

    /** 查某 KR 的全部打卡，按周次升序（打卡日历用） */
    List<FeOkrCheckin> selectByKeyResultId(Long keyResultId);

    /** 查某 KR 某周的打卡（唯一性判定：同一 KR 同一周只允许一条） */
    FeOkrCheckin selectByKrAndWeek(Long keyResultId, Integer cycleWeek);

    /** 批量查多个 KR 的打卡（算最新信心度/进度用，避免 N+1） */
    List<FeOkrCheckin> selectByKeyResultIds(Collection<Long> keyResultIds);

    /** 查某周期某周的打卡（漏填提醒用） */
    List<FeOkrCheckin> selectByCycleAndWeek(Long cycleId, Integer cycleWeek);

    /** 分页查询 */
    PageResult<FeOkrCheckin> selectPage(int pageNum, int pageSize, Long cycleId, Long keyResultId, Long ownerId);

    /** 新增，返回主键 */
    Long insert(FeOkrCheckin checkin);

    /** 整行更新 */
    int update(FeOkrCheckin checkin);

    /** 逻辑删除 */
    int deleteById(Long id);
}
