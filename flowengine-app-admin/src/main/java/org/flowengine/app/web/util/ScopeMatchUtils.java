package org.flowengine.app.web.util;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableFieldInfo;
import com.baomidou.mybatisplus.core.metadata.TableInfo;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.springframework.util.StringUtils;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 生效范围（人员 / 部门 / 角色）列的 CSV 精确匹配工具。
 *
 * <p>20261020-chenweihua-修复 get-matched 的子串误匹配（越权取到别人的配置）</p>
 *
 * <p>背景：system_basic_config / system_theme_config / system_tabbar_config / system_watermark_config /
 * system_float_config / system_contextmenu_config / system_blacklist_whitelist_config /
 * system_access_monitoring_config 这 8 张表的 effective_user / effective_dept(ment) / effective_role 列
 * 存的是逗号分隔的 id 列表（客户端 Settings.vue 的 getUserDisplayNameByIdsSync 按 ',' split 后逐个转数字）。</p>
 *
 * <p>原实现用 {@code LIKE '%token%'} 匹配，会命中别的 token 的子串：id=1 的用户能取到
 * effective_user='11' 那行配置（反之亦然），属于跨用户越权读到别人的主题/水印/悬浮球设置。</p>
 *
 * <p>这里改成「按逗号边界精确命中 token」：值本身等于 token，或 token 位于逗号分隔的首 / 中 / 尾位置。
 * 由于列里可能带空格（管理员在客户端手填 "1, 2"），比较前统一去掉空格，否则边界 LIKE 会漏匹配。</p>
 *
 * <p>实现说明：</p>
 * <ul>
 *   <li>列名从 MyBatis-Plus 实体元数据解析（{@code @TableField} 覆盖的 effective_dept / effective_department
 *       两派都能拿到正确列名），不使用用户输入拼 SQL；</li>
 *   <li>匹配值一律走 {@code {0}..{3}} 绑定参数，不做字符串拼接；</li>
 *   <li>只用 SQL92 的 REPLACE + LIKE，MySQL / PostgreSQL / Oracle 通用，不依赖 FIND_IN_SET
 *       这类方言函数（本工程 dev 库是 PostgreSQL，MySQL/Oracle 是备选）；</li>
 *   <li>token 来自 currentUser / currentDepartment / currentRole 这类 id 串，不含 LIKE 通配符 % 和 _。</li>
 * </ul>
 */
public final class ScopeMatchUtils {

    /**
     * 列名缓存：entityClass#property -> 数据库列名
     */
    private static final Map<String, String> COLUMN_CACHE = new ConcurrentHashMap<>();

    private ScopeMatchUtils() {
    }

    /**
     * 按 CSV 边界精确匹配生效范围列。
     *
     * <p>⚠️ <b>调用方必须先用 {@code StringUtils.hasText(token)} 守卫再调用本方法</b>：
     * MyBatis-Plus 的 {@code nested(...)} 会无条件给 consumer 加一对括号，
     * 若在 token 为空时仍然进入 {@code nested}，会拼出 {@code AND ()} 这种非法 SQL
     * （这正是原 {@code like} 实现的同类坑）。本方法自身对空 token 直接返回、不追加条件，
     * 但括号已经由 {@code nested} 加上了，挡不住。</p>
     *
     * @param wrapper     查询构造器
     * @param entityClass 实体类（用于解析真实列名）
     * @param property    实体属性名，如 effectiveUser / effectiveDepartment / effectiveRole
     * @param token       待匹配的值（id 或名称），为空时不追加任何条件
     */
    public static <T> void applyCsvTokenMatch(LambdaQueryWrapper<T> wrapper, Class<T> entityClass, String property, String token) {
        if (!StringUtils.hasText(token)) {
            return;
        }
        String column = resolveColumn(entityClass, property);
        String value = token.trim();
        // 去空格后再比：管理员手填的 "1, 2" 在带空格时边界 LIKE 会全部落空
        String expr = "REPLACE(" + column + ", ' ', '')";
        wrapper.apply(
            "(" + expr + " = {0} OR " + expr + " LIKE {1} OR " + expr + " LIKE {2} OR " + expr + " LIKE {3})",
            value,
            value + ",%",
            "%," + value,
            "%," + value + ",%");
    }

    /**
     * 解析实体属性对应的数据库列名。
     *
     * <p>优先用 MyBatis-Plus 的表元数据（与 like/eq 生成的 SQL 列名同源），
     * 元数据未就绪时退到实体字段上的 {@code @TableField(value)}，最后才用驼峰转下划线兜底。</p>
     */
    private static String resolveColumn(Class<?> entityClass, String property) {
        String cacheKey = entityClass.getName() + "#" + property;
        return COLUMN_CACHE.computeIfAbsent(cacheKey, key -> {
            TableInfo tableInfo = TableInfoHelper.getTableInfo(entityClass);
            if (tableInfo != null) {
                for (TableFieldInfo fieldInfo : tableInfo.getFieldList()) {
                    if (property.equals(fieldInfo.getProperty())) {
                        return fieldInfo.getColumn();
                    }
                }
            }
            try {
                Field field = entityClass.getDeclaredField(property);
                TableField tableField = field.getAnnotation(TableField.class);
                if (tableField != null && StringUtils.hasText(tableField.value())) {
                    return tableField.value();
                }
            } catch (NoSuchFieldException ignored) {
                // 继续走驼峰兜底
            }
            return camelToUnderline(property);
        });
    }

    private static String camelToUnderline(String property) {
        StringBuilder sb = new StringBuilder(property.length() + 8);
        for (int i = 0; i < property.length(); i++) {
            char c = property.charAt(i);
            if (Character.isUpperCase(c)) {
                if (i > 0) {
                    sb.append('_');
                }
                sb.append(Character.toLowerCase(c));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
