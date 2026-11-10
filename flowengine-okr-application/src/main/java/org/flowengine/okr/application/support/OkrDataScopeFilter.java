package org.flowengine.okr.application.support;

import org.flowengine.okr.domain.enums.OkrDataScopeEnum;

import java.util.List;

/**
 * 数据权限过滤条件（值对象）。
 *
 * <p>20261010-chenweihua：放在 application/support 而不是 domain，因为它描述的是
 * 「本次查询怎么过滤」这个应用层关注点，领域层不该知道「当前登录人」这件事。
 *
 * <p><b>前三个字段的语义必须由 scope 统一解释，不能各查各的</b>：
 * 同一个 {@code deptIds} 在 ALL 档位下应当被忽略，在 DEPT 档位下是白名单，
 * 在 SELF 档位下同样被忽略（只看 userId）。若调用方自行解读，
 * 就会出现「某个查询忘了忽略 deptIds，把全公司数据按部门切了一遍」这类静默偏差。
 *
 * <p>20261110-chenweihua：加了第四个字段 {@code loginDeptId}（登录人<b>自己所在</b>的部门）。
 * 它和 {@code deptIds} 不是一回事，也不可以互相推导：{@code deptIds} 是
 * 「本部门及下级」即一棵子树，{@code loginDeptId} 是子树的<b>根那一个点</b>。
 * 目标可见性的 {@code dept}（仅本部门）与 {@code dept_sub}（本部门及下级）两档
 * 要判的是「我是不是目标所在部门的人 / 我的部门在不在目标的部门子树里」，
 * 拿 {@code deptIds} 判会把上级的目标也算成「我能看」，档位之间就没有区别了。
 * 之所以放在这里而不是让服务层直接读 {@code LoginHelper}：可见性判定要能在单测里
 * 构造「登录人在研发部、目标在总经办」这类组合，静态工具类做不到。
 */
public record OkrDataScopeFilter(OkrDataScopeEnum scope, List<Long> deptIds, Long userId, Long loginDeptId) {

    /** 全公司可见：不附加任何条件（超管/公开墙不需要 loginDeptId） */
    public static OkrDataScopeFilter all() {
        return new OkrDataScopeFilter(OkrDataScopeEnum.ALL, List.of(), null, null);
    }

    /**
     * 本部门及下级。
     *
     * @param deptIds 可见部门（本部门 + 全部下级），来自 sys_dept 递归
     * @param userId  当前登录用户
     */
    public static OkrDataScopeFilter dept(List<Long> deptIds, Long userId) {
        return dept(deptIds, userId, null);
    }

    /**
     * 本部门及下级，并带上登录人所在部门（可见性 dept / dept_sub 判定需要）。
     *
     * @param loginDeptId 登录人自己的部门，null = 拿不到（未登录/未分配部门），
     *                    此时可见性的部门叠加档一律不生效，按既有口径判定
     */
    public static OkrDataScopeFilter dept(List<Long> deptIds, Long userId, Long loginDeptId) {
        return new OkrDataScopeFilter(OkrDataScopeEnum.DEPT,
                deptIds == null ? List.of() : List.copyOf(deptIds), userId, loginDeptId);
    }

    /** 仅本人 */
    public static OkrDataScopeFilter self(Long userId) {
        return self(userId, null);
    }

    /** 仅本人，并带上登录人所在部门（个人视图下仍要能判 dept 档目标的叠加可见性） */
    public static OkrDataScopeFilter self(Long userId, Long loginDeptId) {
        return new OkrDataScopeFilter(OkrDataScopeEnum.SELF, List.of(), userId, loginDeptId);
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
