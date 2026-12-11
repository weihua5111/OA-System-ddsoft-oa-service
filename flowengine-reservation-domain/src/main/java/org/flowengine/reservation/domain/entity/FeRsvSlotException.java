package org.flowengine.reservation.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 时段例外（对排班的临时覆盖）。
 * 对应 fe_rsv_slot_exception。
 *
 * <p><b>存在的理由</b>：排班规则是长期的（每周一三五），现实里总有临时变动
 * （某天全馆停电、某天门诊加号、临时停诊）。若每次都去改排班规则，
 * 改完再改回来，且期间所有人共用的规则被反复改动极易互相覆盖。
 * 例外表把「某一天的例外」限定在一行内，不影响长期规则。
 *
 * <p><b>三种例外类型</b>（exception_type）：
 * close 整日关闭（停诊/停电，time_from/time_to 为空）；
 * partial 部分时段关闭（如上午门诊、下午加号，填具体时间范围）；
 * capacity 临时调整名额（不关闭只改容量，如加号到 20 个号）。
 */
@Data
@Accessors(chain = true)
public class FeRsvSlotException implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long serviceId;

    /** 为空=整服务层面的例外；有值=只针对该资源 */
    private Long resourceId;

    /** 例外生效日期 */
    private LocalDate exceptionDate;

    /** 例外类型：close 整日关闭 / partial 部分时段关闭 / capacity 调整名额 */
    private String exceptionType;

    /**
     * 例外起始时间（含）。
     * 只有 partial 类型需要填，其余类型为空——用空值而非给一个魔法时间（如 00:00）
     * 是为了让「整日」和「部分」在数据上可区分，查询整日关闭时不必加时间条件。
     */
    private LocalTime timeFrom;

    /** 例外截止时间（不含），仅 partial 类型需要 */
    private LocalTime timeTo;

    /** 调整后的名额数，仅 capacity 类型需要；为 null 表示该类型不用此字段 */
    private Integer capacity;

    /** 例外原因，后台与用户端均可见（如「设备维护」） */
    private String reason;

    /** 逻辑删除标记，不加 @TableLogic，理由同 FeRsvService#delFlag */
    private String delFlag;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;

    /**
     * 例外的时间范围是否覆盖该时段。
     * 用<b>相交</b>而非「完全包含」：关闭 10:00-11:00 而时段是 09:30-10:30 时，
     * 该时段有一半在关闭范围内，必须整档剔除，否则用户会约到一个有一半已停诊的时段。
     */
    public boolean covers(FeRsvSlot slot) {
        if (this.timeFrom == null || this.timeTo == null) {
            // 没填时间范围的 partial 例外按整日处理，与 close 同义
            return true;
        }
        return slot.getStartTime().isBefore(this.timeTo) && slot.getEndTime().isAfter(this.timeFrom);
    }

    /**
     * 例外是否作用于该时段的资源。
     * 服务级例外（resourceId=null）适用于全部时段；
     * 资源级例外只作用于自己的那些时段，否则会把别的资源名额也改了。
     */
    public boolean matchesResource(FeRsvSlot slot) {
        return this.resourceId == null || this.resourceId.equals(slot.getResourceId());
    }
}
