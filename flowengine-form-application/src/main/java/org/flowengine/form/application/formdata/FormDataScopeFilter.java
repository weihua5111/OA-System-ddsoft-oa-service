package org.flowengine.form.application.formdata;

import java.util.List;

/**
 * 20261013-chenweihua: 表单数据的行级过滤条件（值对象）
 *
 * <p>与 OKR 域的 {@code OkrDataScopeFilter} 同构但<b>刻意不复用</b>：
 * 跨模块依赖会把两个业务的权限口径绑在一起，改一边就可能悄悄改掉另一边。
 * 这里只抄结构，不共享代码。</p>
 *
 * <p><b>三个字段的语义必须由 scope 统一解释</b>：同一个 {@code deptIds} 在 ALL 档位下
 * 应当被忽略，在部门档位下是白名单，在 SELF 档位下同样被忽略。
 * 若调用方自行解读，就会出现「某个查询忘了忽略 deptIds，把全公司数据按部门切了一遍」
 * 这类静默偏差。</p>
 *
 * @param scope     数据权限档位
 * @param deptIds   可见部门 ID 列表（ALL / SELF 档位下无意义）
 * @param userId    当前登录用户 ID（仅 SELF 档位使用）
 * @param userName  当前登录用户名（SELF 档位按 starter 过滤时使用）
 * @author chenweihua
 */
public record FormDataScopeFilter(FormDataScopeEnum scope, List<String> deptIds,
                                  Long userId, String userName) {

    /** 全表可见：不附加任何条件 */
    public static FormDataScopeFilter all() {
        return new FormDataScopeFilter(FormDataScopeEnum.ALL, List.of(), null, null);
    }

    /** 本部门 / 本部门及下级（两者都用可见部门白名单表达，差别在可见部门怎么算） */
    public static FormDataScopeFilter dept(List<String> deptIds, Long userId, String userName) {
        return new FormDataScopeFilter(FormDataScopeEnum.DEPT,
            deptIds == null ? List.of() : List.copyOf(deptIds), userId, userName);
    }

    /** 仅本人 */
    public static FormDataScopeFilter self(Long userId, String userName) {
        return new FormDataScopeFilter(FormDataScopeEnum.SELF, List.of(), userId, userName);
    }

    /** 是否完全不限定范围（调用方应优先问本方法，别自己写 scope == ALL） */
    public boolean unlimited() {
        return scope == FormDataScopeEnum.ALL;
    }

    /**
     * 本过滤条件是否保证「查不到任何数据」。
     *
     * <p><b>这是最该被调用方检查的一个状态。</b>
     * 当部门档位却拿不到 deptIds（未登录、账号未分配部门）时，若直接把空集合丢进
     * SQL 的 {@code IN ()}，MyBatis-Plus 会<b>静默忽略</b>该条件，
     * 等于把过滤整个丢掉、直接变成全公司可见 —— 代码看起来做了过滤，实际什么都没过滤。
     * 因此调用方必须先判本方法，为 true 时直接返回空结果，不要走到 SQL。</p>
     */
    public boolean deniesAll() {
        return switch (scope) {
            case DEPT, DEPT_AND_CHILD -> deptIds.isEmpty();
            case SELF -> userId == null && (userName == null || userName.isBlank());
            case ALL -> false;
        };
    }

    /** 是否需要按部门过滤 */
    public boolean filterByDept() {
        return (scope == FormDataScopeEnum.DEPT || scope == FormDataScopeEnum.DEPT_AND_CHILD)
            && !deptIds.isEmpty();
    }

    /** 是否需要按创建人过滤（SELF 档位） */
    public boolean filterByStarter() {
        return scope == FormDataScopeEnum.SELF
            && (userId != null || (userName != null && !userName.isBlank()));
    }

    /**
     * SELF 档位下用于匹配 {@code starter} 列的实际值。
     *
     * <p>物理表的 starter 列存的是<b>用户名</b>（登录名）而不是用户 ID，
     * 所以优先用 userName；拿不到用户名时没有可用的匹配值，返回 null
     * 由调用方走 deniesAll 分支。</p>
     */
    public String starterValue() {
        return (userName == null || userName.isBlank()) ? null : userName;
    }
}
