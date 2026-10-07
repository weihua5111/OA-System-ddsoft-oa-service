package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 时段库存。
 * 20261007-chenweihua：对应 fe_rsv_slot，是「某资源某天某一段时间可约 N 份」的可占位行。
 * 前面P2-9/P2-10 建的时段规则（fe_rsv_slot_rule）只是模板，真正被下单扣减的是本表。
 *
 * <p><b>为什么规则与库存分表</b>：规则条数少且长期不变，库存随日期滚动生成
 * （gen_ahead_days 天 × 每天几十档× 多个资源），量级差两三个数量级。
 * 合表会导致「改一次配置」要更新成千上万行已生成库存。
 *
 * <p><b>本表最重要的使用纪律</b>：booked_count / locked_count 的增减
 * <b>只能</b>走 {@code FeRsvSlotMapper} 里的条件更新（reserve/release），
 * 严禁先 select 出实体再 set 字段后 updateById——那是本系统最容易写出超卖的地方，
 * 且超卖不报错、日志干净，事后只能靠对账发现。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_slot")
public class FeRsvSlot implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long serviceId;

    /** 为空=服务级公共库存（谁都可约）；有值=该资源的专属库存 */
    private Long resourceId;

    private LocalDate slotDate;

    private LocalTime startTime;

    private LocalTime endTime;

    /** 场次名称，后台与用户端展示用（如「上午门诊」）；可空 */
    private String sessionName;

    /** 总名额数，扣减的基准值 */
    private Integer capacity;

    /**
     * 已占用名额数。
     * 只允许通过条件更新 {@code booked_count = booked_count + n} 增减，
     * 直接赋值等于凭空造出或抹掉一份占用，库存数字从此不可信。
     */
    private Integer bookedCount;

    /**
     * 锁定名额数（下单流程中的临时占位）。
     * 与booked_count 分开是因为锁定有时效（hold_minutes 到期自动释放），
     * 混在一个字段里就无法区分「已成交」与「还在流程中」，超时释放会误伤已成交单。
     */
    private Integer lockedCount;

    /** 候补人数。候补是排队信息不是库存，不参与扣减，仅供展示与叫号 */
    private Integer waitlistCount;

    /**
     * 时段状态：open 可约 / closed 关闭 / full 已满（可由容量耗尽派生，
     * 但停诊、检修这类主动关闭只能靠此字段表达）。
     * 不落remain 同理——remain 是派生值，见 DDL 注释。
     */
    private String status;

    /**
     * 乐观锁版本。
     * 只在「读取—判断—写回」的场景使用（如释放时确认 booked_count 仍是自己见过的那份）；
     * 单纯增减计数不需要它，计数本身已在条件更新里带了容量约束。
     */
    private Integer version;

    /** 生成来源：rule 规则展开 / manual 手工 / exception 例外加场 */
    private String genSource;

    /** 逻辑删除标记，不加 @TableLogic，理由同 FeRsvService#delFlag */
    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    /**
     * 剩余名额。
     * 20261007-chenweihua：刻意不落库，落库会产生两个真相来源——
     * 扣减只改booked_count 不改 remain 时两者必然漂移，且漂移后无法判断哪个是真值。
     *
     * @return capacity - booked_count - locked_count，不小于 0
     */
    public int remain() {
        int capacity = this.capacity == null ? 0 : this.capacity;
        int booked = this.bookedCount == null ? 0 : this.bookedCount;
        int locked = this.lockedCount == null ? 0 : this.lockedCount;
        // 夹到 0：出现负数说明历史数据已被写坏（人工改库或并发覆盖），
        // 展示层拿到负数会渲染出"-3 个可用"这种用户看不懂的东西
        return Math.max(0, capacity - booked - locked);
    }

    /**
     * 时段的身份键。
     * 20261007-chenweihua：与唯一索引 uk_rsv_slot
     * (service_id, resource_id, slot_date, start_time, end_time) 保持同一口径——
     * 生成任务判「这个时段是否已存在」必须与数据库的判重规则完全一致，
     * 两处口径一旦不同，就会出现「内存认为不存在、插入撞唯一冲突」的重复尝试。
     */
    public String identityKey() {
        return serviceId + "|" + resourceId + "|" + slotDate + "|" + startTime + "|" + endTime;
    }
}