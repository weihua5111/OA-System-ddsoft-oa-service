package org.flowengine.okr.application.support;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.okr.application.service.ChangeLogApplicationService;
import org.flowengine.okr.domain.enums.ChangeActionEnum;
import org.springframework.stereotype.Component;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 自动留痕器（方案 §4 M7「自动留痕」的落地点）。
 *
 * <p>20261106-chenweihua：M7 要求「目标与 KR 的每一次改动都留下谁、何时、从什么改成什么、为什么」，
 * 而 PRD §3.13 的变更时间线要按<b>字段</b>展示前后值（修改目标值 / 改权重 / 状态变更…）。
 * 本类是这两条要求唯一的公共实现点——把「逐字段比对 + jsonb 编码 + 操作人口径」
 * 写在 6 个应用服务里必然写出 6 份细微差别的口径，而留痕的价值恰恰在于口径一致。
 *
 * <p><b>为什么留痕器自己取登录人，而不是让调用方传</b>：
 * 写路径的方法签名（update(abandon…)）没有操作人参数，逐个加会把 20 多个方法签名
 * 和它们的全部调用点（含定时任务）一起改一遍；而操作人在语义上就是「当前会话的人」，
 * 由边界设施读取比由调用方自报更可信——调用方传错或被伪造都会污染审计。
 *
 * <p><b>没有登录态时（定时任务 / 免登）不静默丢日志</b>：
 * 记为「系统」并留 warn。留一行看不出真人的记录，好过一行都没有；
 * 但也不伪造一个 user_id，那会把责任安到某个具体的人头上。
 *
 * <p><b>为什么只增字段而不做 update</b>：留痕是事实，事实不修正只追加；
 * 记错了就再记一条说明，改旧行等于篡改证据。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OkrChangeRecorder {

    /** 目标类型（与 {@code ChangeLogApplicationService.TARGET_TYPES} 白名单一致） */
    public static final String TYPE_CYCLE = "cycle";
    public static final String TYPE_OBJECTIVE = "objective";
    public static final String TYPE_KEY_RESULT = "key_result";
    /**
     * 计划层留痕类型。
     * 开发时间：2026-11-10 作者：chenweihua —— 与 fe_okr_change_log.target_type 的取值口径一致，
     * 变更页按 target_type 筛选，缺了这个常量计划改动就没有归属可查。
     */
    public static final String TYPE_PLAN = "plan";
    public static final String TYPE_BLOCKER = "blocker";
    public static final String TYPE_SCORE = "score";

    /** 无登录态（定时任务、免登接口）时的操作人姓名 */
    private static final String SYSTEM_OPERATOR = "系统";

    /**
     * 不参与留痕的字段。
     *
     * <p>审计列（create/update/del_flag/tenant/version）每次写库都必然变，
     * 记下来只会把真正的一条改动埋在四条噪音里；
     * id 是主键不是业务字段；ownerName 是无表列的展示字段（由 ownerId 翻译），
     * 记它等于把同一次改动记两遍。
     *
     * <p>progress / currentValue / score 是<b>派生三值</b>，刻意排除在字段级 diff 之外：
     * ①它们只能由打卡链路写入（「任务完成 ≠ KR 达成」红线），若出现在「编辑」留痕里，
     * 看起来就像有人手改了进度，红线在审计上变得无法自证；
     * ②它们的真实变更历史在 {@code fe_okr_checkin} 里逐周留痕，还带信心度与进展说明，
     * 比在编辑留痕里抄一份派生值更完整。评分服务用 {@link #record} 显式留痕，不受本清单影响。
     */
    private static final Set<String> NOT_TRACED = Set.of(
            "id", "ownerName", "createBy", "createTime", "updateBy", "updateTime",
            "delFlag", "tenantId", "version", "serialVersionUID",
            "progress", "currentValue", "score");

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 反射字段缓存：留痕写在每个写路径上，不能让每次改动都重新扫一遍 class */
    private static final Map<Class<?>, List<Field>> FIELD_CACHE = new ConcurrentHashMap<>();

    private final ChangeLogApplicationService changeLogService;

    /**
     * 取改动前的字段快照。
     *
     * <p>必须在<b>修改实体之前</b>调用：各服务的 update 都是「查出 exist → 逐字段覆盖 → update」，
     * 改完之后再取就已经是新值了，前后对比会永远相等。
     * 返回浅拷贝即可——被跟踪的字段全是 String / 数值 / 日期这类不可变值。
     */
    public Map<String, Object> trace(Object entity) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        for (Field field : tracedFields(entity.getClass())) {
            snapshot.put(field.getName(), read(field, entity));
        }
        return snapshot;
    }

    /** 整对象快照（新建 / 删除这类「没有对比对象」的动作用） */
    public String snapshotJson(Object entity) {
        return OkrAuditJson.encode(trace(entity));
    }

    /**
     * 编辑留痕：逐个比对字段，<b>实际改了几个字段就写几条</b>。
     *
     * <p>一次 update 写一条整对象快照看似更省事，实际不可用：变更页要按「改了目标值」
     * 这类条件筛选与统计，整对象快照无法区分改了 1 个字段还是 10 个，
     * 前后值对比也只能展示两坨 JSON。
     *
     * @param before {@link #trace} 在改动前取好的快照
     * @param after  改动后的实体
     * @param reason 业务给出的变更原因；为空时退化成字段级描述（不留空，见 ChangeLog 的原因必填约束）
     */
    public void recordFieldChanges(String targetType, Long targetId, Long cycleId,
                                   Map<String, Object> before, Object after, String reason) {
        if (before == null || after == null) {
            // 调用方漏取快照时宁可显式报错，也不要「静默不记」——
            // 自动留痕一旦可以悄悄不发生，它就不再是留痕
            throw new IllegalArgumentException("自动留痕缺少改动前快照或改动后实体");
        }
        Map<String, Object> now = trace(after);
        for (Map.Entry<String, Object> entry : now.entrySet()) {
            Object oldValue = before.get(entry.getKey());
            Object newValue = entry.getValue();
            if (isSameValue(oldValue, newValue)) {
                continue;
            }
            String described = describe(entry.getKey(), oldValue, newValue);
            record(targetType, targetId, cycleId, ChangeActionEnum.UPDATE, entry.getKey(),
                    json(oldValue), json(newValue), hasText(reason) ? reason : described);
        }
    }

    /** 新建留痕：只有 after 一侧有值 */
    public void recordCreate(String targetType, Long targetId, Long cycleId, Object entity, String reason) {
        record(targetType, targetId, cycleId, ChangeActionEnum.CREATE, null, null, snapshotJson(entity),
                hasText(reason) ? reason : "新建");
    }

    /** 删除留痕：只有 before 一侧有值 */
    public void recordDelete(String targetType, Long targetId, Long cycleId, Object entity, String reason) {
        record(targetType, targetId, cycleId, ChangeActionEnum.DELETE, null, snapshotJson(entity), null,
                hasText(reason) ? reason : "删除");
    }

    /**
     * 写一条留痕。
     *
     * <p>{@code beforeJson} / {@code afterJson} 是<b>已编码</b>的 JSON 文本，不是原始值：
     * 落库列是 jsonb，裸字符串（如标题）直接写会被 PostgreSQL 判成非法 JSON。
     * 编码统一走 {@link #json(Object)}（标量）与 {@link #snapshotJson(Object)}（整对象），
     * 由调用方显式选择，避免「传进来的是值还是 JSON」这种猜不出也测不出的二义性。
     */
    public void record(String targetType, Long targetId, Long cycleId, ChangeActionEnum action,
                       String fieldName, String beforeJson, String afterJson, String reason) {
        changeLogService.record(targetType, targetId, cycleId, action, fieldName,
                beforeJson, afterJson, reason, currentOperatorId(), currentOperatorName());
    }

    /** 标量 → jsonb 文本（字符串会带引号，null 返回 null 表示「该侧无值」） */
    public String json(Object value) {
        return value == null ? null : OkrAuditJson.encode(value);
    }

    // ---------- 内部工具 ----------

    private static List<Field> tracedFields(Class<?> type) {
        return FIELD_CACHE.computeIfAbsent(type, t -> {
            List<Field> fields = new ArrayList<>();
            for (Field field : t.getDeclaredFields()) {
                if (field.isSynthetic() || Modifier.isStatic(field.getModifiers())
                        || NOT_TRACED.contains(field.getName())) {
                    continue;
                }
                field.setAccessible(true);
                fields.add(field);
            }
            return List.copyOf(fields);
        });
    }

    private static Object read(Field field, Object target) {
        try {
            return field.get(target);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("留痕取字段失败：" + field.getName(), e);
        }
    }

    /**
     * 值是否相同。
     * BigDecimal 用 compareTo 而不是 equals：{@code 8500.0000} 与 {@code 8500} 是同一个数，
     * 但 equals 为 false——按 equals 判会留下一堆「指标从 8500.0000 改成 8500」的假变更。
     */
    private static boolean isSameValue(Object left, Object right) {
        if (left instanceof BigDecimal a && right instanceof BigDecimal b) {
            return a.compareTo(b) == 0;
        }
        if (left instanceof String a && right instanceof String b) {
            return a.trim().equals(b.trim());
        }
        return Objects.equals(left, right);
    }

    /** 字段级中文描述，用于没有业务原因时的 change_reason */
    private static String describe(String fieldName, Object oldValue, Object newValue) {
        return fieldName + "：" + formatValue(oldValue) + " → " + formatValue(newValue);
    }

    private static String formatValue(Object value) {
        if (value == null) {
            return "（空）";
        }
        if (value instanceof BigDecimal decimal) {
            return decimal.stripTrailingZeros().toPlainString();
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime.format(DATE_TIME);
        }
        if (value instanceof LocalDate date) {
            return date.toString();
        }
        return String.valueOf(value);
    }

    private static boolean hasText(String text) {
        return text != null && !text.isBlank();
    }

    /** 操作人 id：取不到登录态返回 null（宁缺毋伪） */
    private Long currentOperatorId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            log.warn("OKR 自动留痕取不到登录用户，按系统操作记录：{}", e.getMessage());
            return null;
        }
    }

    /** 操作人姓名：昵称优先（与页面负责人列同一口径），无登录态记「系统」 */
    private String currentOperatorName() {
        try {
            String nickname = LoginHelper.getNickName();
            if (hasText(nickname)) {
                return nickname;
            }
            String username = LoginHelper.getUsername();
            // 取不到昵称也取不到账号时才是「系统」。原来只兜异常分支，
            // 而 LoginHelper 无会话时是「返回 null」而不是抛异常，
            // 于是操作人姓名会静默变成空——留痕表上最不该空的两个字段之一就是「谁干的」
            return hasText(username) ? username : SYSTEM_OPERATOR;
        } catch (Exception e) {
            return SYSTEM_OPERATOR;
        }
    }
}
