package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvSlot;

import java.time.LocalDate;
import java.util.List;

/**
 * 时段库存仓储。
 * 20261007-chenweihua：领域层只认这个端口，不认 Mapper。
 * 扣减类方法（reserve/release）刻意放在仓储而非应用层，
 * 因为它们的价值恰恰在于「不暴露实体给调用方改」——只给一个扣减方法，
 * 调用方就不可能绕开条件更新去写 booked_count。
 */
public interface FeRsvSlotRepository {

    /**
     * 条件占用一个时段的库存。
     *
     * @param slotId 时段主键
     * @param count  占用份数，小于 1 按 1 处理
     * @return 影响行数；0 表示抢位失败（容量不足 / 时段已关闭 / 时段不存在）
     */
    int reserve(Long slotId, int count);

    /**
     * 条件占用一组时段，整组要么全扣上要么全不扣。
     *
     * @param slotIds 时段主键列表，为空直接返回 0
     * @param count   每个时段各占用几份
     * @return 影响行数；等于 slotIds.size() 才算成功
     */
    int reserveAll(List<Long> slotIds, int count);

    /**
     * 条件释放一个时段的库存。
     *
     * @param slotId 时段主键
     * @param count  释放份数
     * @return 影响行数；0 表示已释放过或时段不存在
     */
    int release(Long slotId, int count);

    /**
     * 批量释放一组时段。
     *
     * @param slotIds 时段主键列表，为空直接返回 0
     * @param count   每个时段各释放几份
     * @return 实际释放成功的时段数
     */
    int releaseAll(List<Long> slotIds, int count);

    /**
     * 按主键查时段（只查未删除）。
     *
     * @param id 时段主键
     * @return 时段实体，不存在返回 null
     */
    FeRsvSlot selectById(Long id);

    /**
     * 列出某服务某日期区间内可约的时段，供前台时段选择器用。
     *
     * @param serviceId  服务主键
     * @param resourceId 资源主键，为空表示不限资源
     * @param dateFrom   起始日期（含）
     * @param dateTo     截止日期（含）
     * @return 时段列表，按日期与起始时间升序；已关闭时段也会返回，由调用方决定是否展示
     */
    List<FeRsvSlot> listByServiceAndDate(Long serviceId, Long resourceId, LocalDate dateFrom, LocalDate dateTo);

    /**
     * 列出某资源某天已生成的时段，用于生成任务做「已存在则跳过」的判重。
     *
     * @param resourceId 资源主键，为空表示服务级公共库存
     * @param date       日期
     * @return 已存在的时段列表
     */
    List<FeRsvSlot> listExisting(Long serviceId, Long resourceId, LocalDate date);

    /**
     * 批量新增时段库存。
     * 生成任务用：整批一次写入而非逐条，否则一个服务几十档 × 30 天就是上千次往返。
     *
     * @param slots 时段列表
     * @return 影响行数
     */
    int insertBatch(List<FeRsvSlot> slots);

    /**
     * 逻辑删除时段。
     *
     * @param id 时段主键
     * @return 影响行数，带 del_flag='0' 谓词避免重复删除静默成功
     */
    int deleteById(Long id);
}