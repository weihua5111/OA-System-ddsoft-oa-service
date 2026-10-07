package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.reservation.infrastructure.po.RsvSlotStockPO;

import java.util.List;

/**
 * 时段库存的直读 Mapper（配置域库存端口就绪前的临时实现）。
 * 20261007-chenweihua：本类存在的唯一理由是「运行域不能因为配置域没做完就无法验证」。
 * 扣减与释放必须写在这里而不是用先查后写——
 *
 * <p><b>为什么不能用 BaseMapper 的 update</b>：防超卖的唯一正确写法是让数据库在
 * 一条语句里判断容量，即 {@code UPDATE ... SET booked_count = booked_count + n
 * WHERE id = ? AND booked_count + n <= capacity AND version = ?}。
 * 拆成「先 SELECT 看余量再 UPDATE」时，两个并发请求会同时看到余量 1，
 * 各自都判定可约，结果是 2 个人约到 1 个座位——这是预约系统最严重的事故，
 * 而且不报错，只有到现场才发现。
 *
 * <p>version 一并参与谓词，是为了让「扣减」与「改约释放」这种并发操作串行化，
 * 避免 booked_count 被回滚覆盖。
 */
public interface RsvSlotStockMapper extends BaseMapper<RsvSlotStockPO> {

    /**
     * 条件扣减库存，容量不足或版本冲突时影响行数为 0。
     *
     * @param slotId   时段主键
     * @param count    扣减份数
     * @param capacity 该时段的容量上限（由调用方从同一事务外读到的值传入，仅作双重保险）
     * @param version  期望的当前版本号
     * @return 影响行数，0 表示已被约满或并发冲突
     */
    @Update("UPDATE fe_rsv_slot SET booked_count = booked_count + #{count}, version = version + 1, "
        + "update_time = NOW() WHERE id = #{slotId} AND del_flag = '0' AND status = 'open' "
        + "AND version = #{version} AND booked_count + #{count} <= capacity "
        + "AND booked_count + #{count} <= #{capacity}")
    int reserve(@Param("slotId") Long slotId, @Param("count") int count,
                @Param("capacity") int capacity, @Param("version") int version);

    /**
     * 条件释放库存。
     * 20261007-chenweihua：用 GREATEST 兜底而不是让 booked_count 变负——
     * 取消与改约的释放可能因重复提交或补偿任务各执行一次，
     * 减成负数会把这个时段变成「永远约不满」的幽灵状态，且从界面上完全看不出原因。
     *
     * @param slotId  时段主键
     * @param count   释放份数
     * @param version 期望的当前版本号
     * @return 影响行数
     */
    @Update("UPDATE fe_rsv_slot SET booked_count = GREATEST(booked_count - #{count}, 0), "
        + "version = version + 1, update_time = NOW() "
        + "WHERE id = #{slotId} AND del_flag = '0' AND version = #{version}")
    int release(@Param("slotId") Long slotId, @Param("count") int count, @Param("version") int version);

    /**
     * 按主键取库存行（扣减前取 version 与 capacity 用）。
     * 这一步的读取不用于判断能否约——真正的判断在 {@link #reserve} 的条件里，
     * 这里只负责拿到 version 以组装条件更新。
     *
     * @param slotId 时段主键
     * @return 库存行，不存在返回 null
     */
    @Select("SELECT id, service_id, resource_id, capacity, booked_count, locked_count, version, status "
        + "FROM fe_rsv_slot WHERE id = #{slotId} AND del_flag = '0'")
    RsvSlotStockPO selectStock(@Param("slotId") Long slotId);

    /**
     * 批量取库存行。
     *
     * @param slotIds 时段主键集合
     * @return 库存行列表
     */
    @Select("<script>SELECT id, service_id, resource_id, capacity, booked_count, locked_count, version, status "
        + "FROM fe_rsv_slot WHERE del_flag = '0' AND id IN "
        + "<foreach collection='slotIds' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
        + "</script>")
    List<RsvSlotStockPO> selectStockBatch(@Param("slotIds") List<Long> slotIds);

    /**
     * 按「服务 + 资源 + 日期 + 起止时刻」定位时段主键。
     * 20261007-chenweihua：周期预约要为每个重复日期找到当天的时段行，
     * 而子单只能拿到日期与时刻（模板里存的是基准时段的时刻），
     * 必须回查时段表才能把「第 3 期」落到具体库存行上。
     * 命中唯一索引 uk_rsv_slot 的四个键，故最多返回一行。
     *
     * @param serviceId  服务主键
     * @param resourceId 资源主键，可为空（号源类服务不区分资源）
     * @param slotDate   日期
     * @param startTime  开始时刻
     * @param endTime    结束时刻
     * @return 时段主键，找不到返回 null
     */
    @Select("<script>SELECT id FROM fe_rsv_slot WHERE del_flag = '0' AND status = 'open' "
        + "AND service_id = #{serviceId} AND slot_date = #{slotDate} "
        + "AND start_time = #{startTime} AND end_time = #{endTime} "
        + "<if test='resourceId != null'>AND resource_id = #{resourceId}</if>"
        + "<if test='resourceId == null'>AND resource_id IS NULL</if>"
        + " LIMIT 1</script>")
    Long selectSlotIdByKey(@Param("serviceId") Long serviceId, @Param("resourceId") Long resourceId,
                           @Param("slotDate") java.time.LocalDate slotDate,
                           @Param("startTime") java.time.LocalTime startTime,
                           @Param("endTime") java.time.LocalTime endTime);

    /**
     * 取时段的基本信息（日期与起止时刻），周期预约据此推算后续期次的时间。
     *
     * @param slotId 时段主键
     * @return 时段行，不存在返回 null
     */
    @Select("SELECT id, service_id, resource_id, slot_date, start_time, end_time, capacity, "
        + "booked_count, locked_count, version, status FROM fe_rsv_slot "
        + "WHERE id = #{slotId} AND del_flag = '0'")
    RsvSlotStockPO selectSlotTime(@Param("slotId") Long slotId);
}
