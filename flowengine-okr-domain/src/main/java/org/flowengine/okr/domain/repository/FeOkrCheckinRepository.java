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

    /**
     * 查某 KR 某周<b>周打卡</b>（唯一性判定：同一 KR 同一周只允许一条）。
     * 20261110-chenweihua：本方法是周卡专属判据，实现侧必须把 granularity='day' 的
     * 日打卡排除在外，否则某天的一张日卡会占掉该周名额，周卡再也提交不了。
     * 日卡查重走 {@link #selectByKeyResultId} 由应用层按日期判，不额外开口子。
     */
    FeOkrCheckin selectByKrAndWeek(Long keyResultId, Integer cycleWeek);

    /** 批量查多个 KR 的打卡（算最新信心度/进度用，避免 N+1） */
    List<FeOkrCheckin> selectByKeyResultIds(Collection<Long> keyResultIds);

    /** 查某周期某周的打卡（漏填提醒用） */
    List<FeOkrCheckin> selectByCycleAndWeek(Long cycleId, Integer cycleWeek);

    /**
     * 分页查询。
     *
     * <p>20261110-chenweihua（审计 B4）：新增末位 {@code visibleKeyResultIds} —— 调用方已经算好的
     * 「可见 KR 集合」，由实现侧下推成 {@code key_result_id IN (...)}，让 total 与页内行都由数据库
     * 按同一条件算出。此前应用层是「先取 10 万行、再内存 filter + subList」，
     * 一个周期的日卡可达数万行，每翻一页都要把整段结果搬进 JVM。
     *
     * <p>🔴 语义区分：<b>null = 不加这层限制</b>（查全部）；<b>空集合 = 一个 KR 都不可见 ⇒ 空页</b>。
     * 实现侧必须显式处理空集合，不能把它交给 MyBatis-Plus：{@code IN ()} 在 PostgreSQL 是语法错误，
     * 而「顺手当成不过滤」则是越权放出全公司打卡。应用层仍应在拿到空集合时直接短路返回，
     * 免得白跑一条 SQL（见 {@code CheckinApplicationService.page}）。
     *
     * @param pageNum             页码（从 1 开始）
     * @param pageSize            每页条数
     * @param cycleId             周期过滤，null 不限
     * @param keyResultId         单 KR 过滤，null 不限
     * @param ownerId             打卡人过滤，null 不限
     * @param visibleKeyResultIds 可见 KR 集合：null 不限，空集合返回空页
     */
    PageResult<FeOkrCheckin> selectPage(int pageNum, int pageSize, Long cycleId, Long keyResultId, Long ownerId,
                                        Collection<Long> visibleKeyResultIds);

    /** 新增，返回主键 */
    Long insert(FeOkrCheckin checkin);

    /** 整行更新 */
    int update(FeOkrCheckin checkin);

    /** 逻辑删除 */
    int deleteById(Long id);
}
