package org.flowengine.reservation.domain.entity;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;
import org.flowengine.reservation.domain.valueobject.SlotTimeRange;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 时段规则（排班模板）。
 * 对应 fe_rsv_slot_rule，是「规则」而非「时段」本身——
 * 它描述"每周一三五 9:00-12:00 每 30 分钟一档，每档 1 个名额"这样的模板，
 * 由时段生成任务据此把具体时段铺进 fe_rsv_slot 库存表。
 *
 * <p><b>为什么规则与时段库存分表</b>：规则是长期配置、条数少（一条服务几条），
 * 时段库存是随日期滚动生成的量（genAheadDays 天 × 每天几十档 × 多个资源），
 * 把两者放一张表会让「改一次配置」要更新成千上万行。
 * 分表后改规则只动一行，已生成的时段由差异比对决定是否回收，不受规则变更影响。
 */
@Slf4j
@Data
@Accessors(chain = true)
public class FeRsvSlotRule implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 单条规则展开区间的上限。
     * 防止 time_to=23:59 配 interval=1 时算出五万档把内存吃光；
     * 与应用层「一天展开总量上限」呼应，取值一致（500）。
     */
    public static final int MAX_RANGES_PER_RULE = 500;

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
    private String sessions;

    /** 每档名额数 */
    private Integer capacity;

    /**
     * 周期重复配置 JSON：如每周一次、每月 15 号、每两周。
     * 落 jsonb 因为周期表达式的结构随需求扩展（按周/按月/按间隔），
     * 且只在这一行被读取一次，无需独立表。
     */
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

    /**
     * 规则是否在这一天生效（dateFrom/dateTo 均为闭区间，为空表示不限）。
     */
    public boolean isEffectiveOn(LocalDate date) {
        if (this.dateFrom != null && date.isBefore(this.dateFrom)) {
            return false;
        }
        return this.dateTo == null || !date.isAfter(this.dateTo);
    }

    /**
     * 把一条规则展开成若干起止区间。
     *
     * <p>两条路径：配了固定场次就用sessions（运营手工排的场景，如「上午门诊 09:30 一档」），
     * 没配就按 time_from 到 time_to 以 interval_min 滚动切分。
     * 优先 sessions 是因为它表达力更强——滚动切分表达不出不等长的场次。
     *
     * @param objectMapper JSON 解析器由调用方传入，与应用层共用同一套 Jackson 配置
     */
    public List<SlotTimeRange> expandRanges(ObjectMapper objectMapper) {
        List<SlotTimeRange> fixed = parseFixedSessions(this.sessions, objectMapper);
        if (!fixed.isEmpty()) {
            return fixed;
        }
        LocalTime from = this.timeFrom;
        LocalTime to = this.timeTo;
        if (from == null || to == null || !to.isAfter(from)) {
            // 没有时间范围也没有固定场次，规则本身就没配完整。
            // 静默跳过而不是生成零时段：跳过后这一天的时段数量异常，运营从数据上能看出来问题
            log.warn("时段规则 {} 缺少 time_from/time_to 且无固定场次，已跳过", this.id);
            return List.of();
        }
        // 间隔缺省取时段长度：多数场景两者相等，与其给个魔法默认值让配置者困惑，
        // 不如用「不重叠连续铺满」这个最符合直觉的解释
        int step = this.intervalMin != null && this.intervalMin > 0
                ? this.intervalMin
                : (this.slotMinutes != null && this.slotMinutes > 0 ? this.slotMinutes : 30);
        List<SlotTimeRange> ranges = new ArrayList<>();
        LocalTime cursor = from;
        // 循环上限防 runaway：time_to=23:59 配 interval=1 时按上限截断
        while (cursor.isBefore(to)) {
            LocalTime end = cursor.plusMinutes(step);
            // 末档不足整档时按实际结束时间收口，而不是硬撑到 step：
            // 撑到 step 会让该档越界到 time_to 之后，用户看到「17:30-18:00」却在下班后
            ranges.add(new SlotTimeRange(cursor, end.isAfter(to) ? to : end));
            cursor = end;
            if (ranges.size() >= MAX_RANGES_PER_RULE) {
                break;
            }
        }
        return ranges;
    }

    /**
     * 解析固定场次 JSON。
     *
     * <p>解析失败返回空列表而非抛异常：sessions 是 jsonb，运营可能手改成非法结构，
     * 一条坏数据不该让整天的时段生成全部失败。
     * 返回空会让该规则走滚动切分路径，退化但可用。
     */
    private List<SlotTimeRange> parseFixedSessions(String sessions, ObjectMapper objectMapper) {
        if (sessions == null || sessions.isBlank()) {
            return List.of();
        }
        try {
            JsonNode root = objectMapper.readTree(sessions);
            if (!root.isArray()) {
                return List.of();
            }
            List<SlotTimeRange> ranges = new ArrayList<>();
            for (JsonNode node : root) {
                LocalTime start = parseTime(node, "start");
                LocalTime end = parseTime(node, "end");
                if (start != null && end != null && end.isAfter(start)) {
                    ranges.add(new SlotTimeRange(start, end));
                }
            }
            return ranges;
        } catch (Exception e) {
            log.warn("固定场次 JSON 解析失败，将退回滚动切分，原始值={}", sessions, e);
            return List.of();
        }
    }

    private static LocalTime parseTime(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        try {
            // 同时兼容 "09:30" 与 570（秒）两种写法：运营从别处粘贴过来时两种都见过
            if (value.isNumber()) {
                return LocalTime.ofSecondOfDay(value.asInt());
            }
            return LocalTime.parse(value.asText());
        } catch (Exception e) {
            return null;
        }
    }
}
