package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.reservation.infrastructure.persistence.FeRsvSlotPO;

import java.util.List;
import org.flowengine.reservation.domain.entity.FeRsvSlot;

/**
 * 时段库存 Mapper。
 * 20261007-chenweihua：条件扣减 / 释放必须写在这层，因为它们是
 * 「一次数据库往返内完成判定与写入」的原子操作，LambdaUpdateWrapper 表达不了
 * （它拼不出 booked_count + n <= capacity 这种列间比较），硬用会退化成先查后写。
 */
@Mapper
public interface FeRsvSlotMapper extends BaseMapper<FeRsvSlotPO> {

    /**
     * 条件占用名额（防超卖的核心语句）。
     *
     * <p>整个防超卖语义就靠这一条 SQL：
     * <ul>
     *   <li>{@code capacity - booked_count - locked_count >= count}——判定与写入在同一条语句内完成。
     *       数据库先加行级锁再算条件，两个并发事务里只有一个能让条件成立，
     *       另一个的影响行数必然是 0。这是唯一可靠的判据，先查后写在任何隔离级别下都有窗口。</li>
     *   <li>必须扣 {@code locked_count}，与 {@link #reserveAll} 同口径。
     *       20261009-audit：原先这里是 {@code booked_count + count <= capacity}，
     *       账面余量没把锁定算进去，于是「余量 1 且这1 个已被别人锁定」时本条仍会放行，
     *       把别人正在处理中的份额抢走且不报错。锁定是别的事务已扣下的预留，
     *       两条占用路径对同一种状态给出不同答案，就是超卖的定义。</li>
     *   <li>{@code status = 'open'}——已关闭 / 已停诊的时段不接受下单，
     *       否则容量还够但业务上不可约，会出现「有号但约不进来」。</li>
     *   <li>{@code version = version + 1}——每成功一次占用版本自增，
     *       让后续释放与改约能识别出这行数据被谁动过。</li>
     * </ul>
     *
     * @param slotId 时段主键
     * @param count  占用份数，必须 ≥ 1（调用方负责夹紧）
     * @return 影响行数；0 表示容量不足、时段已关闭或时段不存在，三者对用户都是「这个时段约不了」
     */
    @Update("UPDATE fe_rsv_slot "
            + "SET booked_count = booked_count + #{count}, version = version + 1, update_time = NOW() "
            + "WHERE id = #{slotId} AND del_flag = '0' AND status = 'open' "
            + "AND capacity - booked_count - locked_count >= #{count}")
    int reserve(@Param("slotId") Long slotId, @Param("count") int count);

    /**
     * 批量占用：一组时段要么全扣上、要么全不扣。
     *
     * <p><b>为什么不能循环调用 reserve</b>：多时段预约（团体、连号）在循环写法下，
     * 前 3 个时段扣成功、第 4 个容量不足时，前 3 个的扣减已经落库，
     * 要靠额外的补偿逻辑回滚——补偿自身又可能失败，最终留下「扣了没记录」的脏库存。
     * 用 {@code UPDATE ... FROM (VALUES ...)} 把整组判定压进一条语句：
     * 条件写在 WHERE 上，不满足的行不会被更新，而返回值小于时段数即表示整组失败，
     * 由调用方所在事务统一回滚，不存在中间态。
     *
     * <p>可占用上限用 {@code capacity - booked_count - locked_count >= count}：
     * 占用不能吃掉锁定中的名额（锁定是别的事务正在处理中的份额，抢走会导致对方白锁）。
     *
     * <p>VALUES 里的占位符<b>必须</b>显式 cast 成bigint / int：
     * PG 在 {@code UPDATE ... FROM (VALUES (?, ?))} 里拿不到参数类型，
     * 不 cast 会直接报 could not determine data type of parameter。
     *
     * <p>20261009-audit：SET 子句里的目标列<b>不能带关系名限定</b>。
     * 原先这里写成 {@code s.version = s.version + 1, s.update_time = NOW()}，
     * PG 直接报「SET target columns cannot be qualified with the relation name」——
     * 这条语句从未在真库上执行成功过，多时段预约（团体、连号）走到批量路径必然 SQL 报错。
     * 左值写裸列名（{@code version} / {@code update_time}），右值与 WHERE 里才用 {@code s.} 限定。
     *
     * @param slotIds 时段主键列表，不可为空且不可含重复元素（空列表会拼出非法 SQL，重复主键会让返回值对不上）
     * @param count   每个时段各占用几份
     * @return 影响行数；等于 slotIds.size() 表示整组成功，少于则整组失败
     */
    @Update("<script>"
            + "UPDATE fe_rsv_slot s SET booked_count = s.booked_count + v.cnt, "
            + "version = version + 1, update_time = NOW() "
            + "FROM (VALUES "
            + "<foreach collection='slotIds' item='sid' separator=','>"
            + "(CAST(#{sid} AS bigint), CAST(#{count} AS int))</foreach>"
            + ") AS v(sid, cnt) "
            + "WHERE s.id = v.sid AND s.del_flag = '0' AND s.status = 'open' "
            + "AND s.capacity - s.booked_count - s.locked_count >= v.cnt"
            + "</script>")
    int reserveAll(@Param("slotIds") List<Long> slotIds, @Param("count") int count);

    /**
     * 条件释放名额。
     *
     * <p>{@code booked_count >= count} 这个下界是必须的：没有它，
     * 重复释放（取消接口被调两次、或改约与取消同时触发）会把 booked_count 减成负数，
     * 之后所有时段都显示还有余量，表现为「超卖」的反面——无限可约，且同样不报错。
     *
     * @param slotId 时段主键
     * @param count  释放份数
     * @return 影响行数；0 表示已被释放过或时段不存在
     */
    @Update("UPDATE fe_rsv_slot "
            + "SET booked_count = booked_count - #{count}, version = version + 1, update_time = NOW() "
            + "WHERE id = #{slotId} AND del_flag = '0' AND booked_count >= #{count}")
    int release(@Param("slotId") Long slotId, @Param("count") int count);

    /**
     * 批量释放，同样是一条语句完成整组，理由同 reserveAll。
     *
     * <p>与 reserveAll 不同的是：释放失败<b>不抛异常</b>，只如实返回影响行数。
     * 释放是取消流程的善后动作，此时抛异常会让整个取消失败，
     * 结果是用户取消不了、名额也回不来，比少回几个名额更糟。
     *
     * @param slotIds 时段主键列表，不可为空且不可含重复元素
     * @param count   每个时段各释放几份
     * @return 影响行数；小于 slotIds.size() 说明部分时段已不需释放，调用方记日志即可
     */
    @Update("<script>"
            + "UPDATE fe_rsv_slot s SET booked_count = s.booked_count - v.cnt, "
            + "s.version = s.version + 1, s.update_time = NOW() "
            + "FROM (VALUES "
            + "<foreach collection='slotIds' item='sid' separator=','>"
            + "(CAST(#{sid} AS bigint), CAST(#{count} AS int))</foreach>"
            + ") AS v(sid, cnt) "
            + "WHERE s.id = v.sid AND s.del_flag = '0' AND s.booked_count >= v.cnt"
            + "</script>")
    int releaseAll(@Param("slotIds") List<Long> slotIds, @Param("count") int count);

    /**
     * 查时段当前库存快照。
     *
     * <p>刻意<b>不</b>把它作为扣减的前置步骤：占用路径只认 reserve/reserveAll 的影响行数。
     * 本方法只服务于展示查询与「释放前记录当时的数」这类诊断用途。
     *
     * @param slotId 时段主键
     * @return 库存行，不存在返回 null
     */
    @Select("SELECT * FROM fe_rsv_slot WHERE id = #{slotId} AND del_flag = '0' LIMIT 1")
    FeRsvSlot selectStock(@Param("slotId") Long slotId);

    /**
     * 批量插入时段库存。
     *
     * <p>MyBatis-Plus 3.5.17 的 BaseMapper 只有 {@code insert(T)} 单条重载，
     * 批量写入得自己拼多值 VALUES——不能指望 {@code insert(Collection)}，那个方法不存在。
     *
     * <p>唯一的兜底是唯一索引
     * {@code uk_rsv_slot (service_id, resource_id, slot_date, start_time, end_time) WHERE del_flag='0'}：
     * 生成任务并发跑时同一时段只可能有一条，另一批会撞唯一约束。
     * 调用方<b>必须</b>捕获唯一冲突并跳过，不能让它冒泡——
     * 冲突意味着「已经生成过」，是正常情况而非错误。
     *
     * @param slots 时段列表，不可为空
     * @return 影响行数
     */
    @Insert("<script>"
            + "INSERT INTO fe_rsv_slot (id, service_id, resource_id, slot_date, start_time, end_time, "
            + "session_name, capacity, booked_count, locked_count, waitlist_count, status, version, "
            + "gen_source, del_flag, create_by, create_time, update_time) VALUES "
            + "<foreach collection='list' item='s' separator=','>"
            + "(#{s.id}, #{s.serviceId}, #{s.resourceId}, #{s.slotDate}, #{s.startTime}, #{s.endTime}, "
            + "#{s.sessionName}, #{s.capacity}, 0, 0, 0, #{s.status}, 0, #{s.genSource}, '0', "
            + "#{s.createBy}, NOW(), NOW())"
            + "</foreach>"
            + "</script>")
    int insertBatch(@Param("list") List<FeRsvSlot> slots);
}
