package org.flowengine.crm.application.export;

import org.flowengine.common.core.utils.StringUtils;
import org.springframework.stereotype.Component;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 导出行取值器：按列 key 从实体里取值并转成可写进 CSV 的字符串。
 *
 * <p>20261026-chenweihua：
 * <ul>
 *   <li><b>取值用 getter 反射</b>：列 key 是前端发过来的（用户自己在列设置里挑的），
 *       后端不可能为「用户可能挑的任何列」写死取值代码；反射一次后缓存 Method，
 *       避免每行每列都做一次方法查找（导 10 万行 × 20 列就是 200 万次查找）。</li>
 *   <li><b>取不到就留空，不报错</b>：用户挑的列里有「未跟进天数」这种前端算出来的列，
 *       后端实体上没有这个属性 —— 那一列空着是用户能理解的，整份导出失败是用户不能理解的。</li>
 *   <li><b>日期按统一格式</b>：LocalDateTime 用 {@code yyyy-MM-dd HH:mm:ss}，
 *       LocalDate 用 {@code yyyy-MM-dd}；直接 toString 会带上秒/纳秒的零，Excel 里看着像乱码。</li>
 *   <li><b>状态码转展示文案</b>：见 {@link CrmExportLabelRegistry}。</li>
 * </ul>
 */
@Component("crmExportRowValueExtractor")
public class CrmExportRowValueExtractor {

    /** 日期时间格式 */
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 日期格式 */
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /** 实体类 → {属性名 → getter} */
    private final Map<Class<?>, Map<String, Method>> getterCache = new ConcurrentHashMap<>();

    /** 状态码 → 文案 */
    private final CrmExportLabelRegistry labelRegistry;

    public CrmExportRowValueExtractor(CrmExportLabelRegistry labelRegistry) {
        this.labelRegistry = labelRegistry;
    }

    /**
     * 从一行实体里取某列的值并转成字符串。
     *
     * @param row     实体行
     * @param columnKey 列的字段 key
     * @param labels  这一列自带的码 → 文案表；可空，为空时走全局状态码表
     * @return 单元格文本；取不到时是空串（不是 null）
     */
    public String extract(Object row, String columnKey, Map<String, String> labels) {
        if (row == null || StringUtils.isBlank(columnKey)) {
            return "";
        }
        Method getter = findGetter(row.getClass(), columnKey);
        if (getter == null) {
            return "";
        }
        Object value;
        try {
            value = getter.invoke(row);
        } catch (IllegalAccessException | InvocationTargetException e) {
            return "";
        }
        return format(value, labels);
    }

    /** 值转字符串 */
    private String format(Object value, Map<String, String> labels) {
        if (value == null) {
            return "";
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime.format(DATE_TIME);
        }
        if (value instanceof LocalDate date) {
            return date.format(DATE);
        }
        if (value instanceof BigDecimal decimal) {
            // toPlainString：BigDecimal.toString 在大数/小数时会用科学计数法，Excel 认不出来
            return decimal.toPlainString();
        }
        if (value instanceof Boolean flag) {
            return flag ? "是" : "否";
        }
        if (value instanceof String text) {
            // 20261103-chenweihua（BP-10）：列自带的文案表优先 ——
            // 前端渲染这一列用的就是这张表，导出文件必须与屏幕一致。
            if (labels != null) {
                String label = labels.get(text);
                if (label != null) {
                    return label;
                }
            }
            return labelRegistry.labelOf(text);
        }
        return String.valueOf(value);
    }

    /** 找 getter 并缓存 */
    private Method findGetter(Class<?> type, String property) {
        Map<String, Method> getters = getterCache.computeIfAbsent(type, this::scanGetters);
        return getters.get(property);
    }

    /** 扫出该类全部 getter（属性名 → Method） */
    private Map<String, Method> scanGetters(Class<?> type) {
        Map<String, Method> result = new ConcurrentHashMap<>();
        for (Method method : type.getMethods()) {
            if (method.getParameterCount() != 0 || method.getReturnType() == void.class) {
                continue;
            }
            String name = method.getName();
            if (!name.startsWith("get") || name.length() <= 3) {
                continue;
            }
            String property = name.substring(3, 4).toLowerCase(Locale.ROOT) + name.substring(4);
            result.putIfAbsent(property, method);
        }
        return result;
    }
}
