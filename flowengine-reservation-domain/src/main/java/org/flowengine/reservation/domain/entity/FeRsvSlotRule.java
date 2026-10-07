package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 时段规则（排班模板）。
 * 20261007-chenweihua：对应 fe_rsv_slot_rule，是「规则」而非「时段」本身——
 * 它描述"每周一三五 9:00-12:00 每 30 分钟一档，每档 1 个名额"这样的模板，
 * 由时段生成任务据此把具体时段铺进 fe_rsv_slot 库存表。
 *
 * <p><b>为什么规则与时段库存分表</b>：规则是长期配置、条数少（一条服务几条），
 * 时段库存是随日期滚动生成的量（genAheadDays 天 × 每天几十档 × 多个资源），
 * 把两者放一张表会让「改一次配置」要更新成千上万行。
 * 分表后改规则只动一行，已生成的时段由差异比对决定是否回收，不受规则变更影响。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_slot_rule")
public class FeRsvSlotRule implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long serviceId;

    /** 为空=服务级规则；有值=该资源的专属规则 */
    private Long resourceId;

    /** 规则名称，后台展示用 */
    private String ruleName;

    /**
     * 生效星期（0=周日 … 6=周六，遵循 java.time.DayOfWeek 的 +1 偏移约定）。
     * 0 且 weekdays 为空表示"每天都生效"；两者都配时以 weekdays 为准。
     */
    private Integer weekDay;

    /** 多星期生效，逗号分隔（如 1,3,5），与 weekDay 二选一 */
    private String weekdays;

    /** 生效起始日期（含）；为空表示不限起始 */
    private LocalDate dateFrom;

    /** 生效截止日期（含）；为空表示不限截止 */
    private LocalDate dateTo;

    /** 每天生效起始时间（含） */
    private LocalTime timeFrom;

    /** 每天生效截止时间（不含） */
    private LocalTime timeTo;

    /** 时段长度（分钟）：每档占用多久，是 slot_length_min 的兜底值 */
    private Integer slotMinutes;

    /** 可约时长（分钟）：用户实际可预约的时长。两种分开是因为
     * 「占用 60 分钟但只开放后 30 分钟预约」这类场景真实存在（如 60 分钟一档、
     * 每人只约最后 30 分钟的服务窗口），一个字段表达不了 */
    private Integer slotLengthMin;

    /** 时段间隔（分钟）：相邻两档的起点间隔，可小于 slotMinutes 实现「重叠档」 */
    private Integer intervalMin;

    /**
     * 固定场次 JSON：固定场次模式下直接指定每一档的起止时间，
     * 如 {@code [{"start":"09:30","end":"10:00"}]}。
     * 落 jsonb 因为档数不定且每档带独立起止；滚动模式不需要此字段。
     */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String sessions;

    /** 每档名额数 */
    private Integer capacity;

    /**
     * 周期重复配置 JSON：如每周一次、每月 15 号、每两周。
     * 落 jsonb 因为周期表达式的结构随需求扩展（按周/按月/按间隔），
     * 且只在这一行被读取一次，无需独立表。
     */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String repeatWhen;

    /** 规则优先级，生成时段时多条规则重叠时数值大的先生效 */
    private Integer priority;

    /** 状态：0 启用 / 1 停用 */
    private String status;

    /** 逻辑删除标记，不加 @TableLogic，理由同 FeRsvService#delFlag */
    private String delFlag;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
