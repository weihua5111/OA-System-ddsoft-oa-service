package org.flowengine.okr.application.support;

import org.flowengine.okr.domain.enums.OkrDataScopeEnum;

import java.util.List;

/**
 * 数据权限过滤条件（值对象）。
 *
 * <p>20261010-chenweihua：放在 application/support 而不是 domain，因为它描述的是
 * 「本次查询怎么过滤」这个应用层关注点，领域层不该知道「当前登录人」这件事。
 *
 * <p><b>三个字段的语义必须由 scope 统一解释，不能各查各的</b>：
 * 同一个 {@code deptIds} 在 ALL 档位下应当被忽略，在 DEPT 档位下是白名单，
 * 在 SELF 档位下同样被忽略（只看 userId）。若调用方自行解读，
 * 就会出现「某个查询忘了忽略 deptIds，把全公司数据按部门切了一遍」这类静默偏差。
 */
public record OkrDataScopeFilter(OkrDataScopeEnum scope, List<Long> deptIds, Long userId) {

    /** 全公司可见：不附加任何条件 */
    public static OkrDataScopeFilter all() {
        return new OkrDataScopeFilter(OkrDataScopeEnum.ALL, List.of(), null);
    }

    /** 本部门及下级 */
    public static OkrDataScopeFilter dept(List<Long> deptIds, Long userId) {
        return new OkrDataScopeFilter(OkrDataScopeEnum.DEPT,
                deptIds == null ? List.of() : List.copyOf(deptIds), userId);
    }

    /** 仅本人 */
    public static OkrDataScopeFilter self(Long userId) {
        return new OkrDataScopeFilter(OkrDataScopeEnum.SELF, List.of(), userId);
    }

    /**
     * 是否完全不限定范围。
     *
     * <p>20261010-chenweihua：调用方应优先问这个方法，而不是自己写
     * {@code scope == ALL}——把判断收在一处，将来加档位时只需改这里。
     */
    public boolean unlimited() {
        return scope == OkrDataScopeEnum.ALL;
    }

    /**
     * 本过滤条件是否保证「查不到任何数据」。
     *
     * <p>20261010-chenweihua：<b>这是最该被调用方检查的一个状态</b>。
     * 当 DEPT 档位却拿不到 deptIds（未登录、账号未分配部门）时，
     * 若调用方直接把空集合丢进 SQL 的 {@code IN ()}，不同实现的行为并不一致——
     * MyBatis-Plus 会忽略空集合条件，等于<b>把过滤条件整个丢掉</b>，直接变成全公司可见。
     * 这是一个非常隐蔽的越权：代码看起来做了过滤，实际上什么都没过滤。
     * 因此调用方必须先判本方法，为 true 时直接返回空结果，不要走到 SQL。
     */
    public boolean deniesAll() {
        return scope == OkrDataScopeEnum.DEPT && deptIds.isEmpty()
                || scope == OkrDataScopeEnum.SELF && userId == null;
    }

    /** 是否需要按部门过滤 */
    public boolean filterByDept() {
        return scope == OkrDataScopeEnum.DEPT && !deptIds.isEmpty();
    }

    /** 是否需要按负责人过滤 */
    public boolean filterByUser() {
        return scope == OkrDataScopeEnum.SELF && userId != null;
    }
}
