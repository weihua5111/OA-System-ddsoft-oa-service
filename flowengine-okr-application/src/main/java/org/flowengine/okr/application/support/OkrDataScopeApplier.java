package org.flowengine.okr.application.support;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.enums.OkrDataScopeEnum;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;

/**
 * 数据权限的<b>应用点</b>（方案 §4 M10）。
 *
 * <p>20261010-chenweihua：为什么在 {@link OkrDataScopeFilter} 之外还要一个类？
 *
 * <p>{@code Filter} 只回答「过滤条件是什么」，它是值对象、无状态、可穷举单测。
 * 但「每个查询链路有没有真的用它」是另一类问题，而且这是数据权限最常见的失效方式：
 * 条件算对了、没人调用，权限就整个失效，且<b>不报错、无日志</b>。
 * 于是把所有链路共用的判定收拢到本类，让「忘记接线」变成一件需要主动绕开本类才能做到的事。
 *
 * <p><b>三层语义，别混</b>：
 * <ol>
 *   <li>{@link #allowsDept}/{@link #allowsOwner}：单条数据能不能看（内存判定，用于已取回的集合）；</li>
 *   <li>{@link #assertDeptReadable}/{@link #assertOwnerReadable}：越权读单条，<b>抛异常</b>；</li>
 *   <li>{@link #narrowDeptIds}：列表查询下推到 SQL 前的部门收窄。</li>
 * </ol>
 *
 * <p><b>为什么详情用抛异常而不是返回空</b>：列表静默返回空是合理的
 * （不泄露「存在但你看不到」）；但详情静默返回空会被调用方当成「记录已删除」，
 * 继续往下走变成空指针或缺字段——把一个权限问题伪装成一个数据问题。
 * 权限问题必须报成权限问题。
 *
 * <p><b>为什么 DEPT 档位下 {@code allowsDept(null)} 返回 false</b>：
 * 数据没有 deptId 时，若因为「无法比较」而放行，就等于给所有脏数据开了后门。
 * 收紧的代价是少量历史数据看不到，可以通过补 deptId 修；放宽的代价是越权且无感。
 */
public final class OkrDataScopeApplier {

    private final OkrDataScopeFilter filter;

    public OkrDataScopeApplier(OkrDataScopeFilter filter) {
        this.filter = filter == null ? OkrDataScopeFilter.dept(List.of(), null) : filter;
    }

    /** 当前档位（前端按码值切文案） */
    public OkrDataScopeEnum scope() {
        return filter.scope();
    }

    /**
     * 当前档位限定的用户 id（仅 SELF 有值）。
     *
     * <p>20261010-chenweihua：暴露它是为了让 SELF 档位的查询链路能把
     * ownerId 强制成当前用户——否则调用方传一个别人的 ownerId 就能绕过「仅本人」，
     * 这是 SELF 档位唯一也是最容易被忽略的漏洞口。
     */
    public Long userId() {
        return filter.userId();
    }

    /** 当前档位的可见部门（仅 DEPT 有值） */
    public List<Long> deptIds() {
        return filter.deptIds();
    }

    /**
     * 登录人<b>自己所在</b>的部门（不是「本部门及下级」那棵子树）。
     *
     * <p>20261110-chenweihua：目标可见性的 dept / dept_sub 两档要按「点」判，
     * 而 {@link #deptIds()} 给的是「子树」，两者混用会让「仅本部门」和
     * 「本部门及下级」在实现上退化成同一档。null 表示拿不到（未登录/未分配部门），
     * 调用方此时应当<b>不放行</b>而不是放行，与 {@link #allowsDept} 的收紧取向一致。
     */
    public Long loginDeptId() {
        return filter.loginDeptId();
    }

    /** 是否处于「查不到任何数据」状态 */
    public boolean deniesAll() {
        return filter.deniesAll();
    }

    /**
     * 是否处于「全部放行」档位（超管，或公开墙/公司看板这类公司级数据）。
     *
     * <p>20261110-chenweihua：可见性判定需要显式问这一档——「超管能不能看 private 目标」
     * 是个需要写下来的结论，而不是靠 {@code allowsDept} 在 unlimited 时顺手返回 true 蒙出来。
     * 蒙出来的那条一旦将来给 ALL 档位加了部门限制（例如按租户切），就会静默变成越权。
     */
    public boolean unlimited() {
        return filter.unlimited();
    }

    /**
     * 单条数据是否允许读取（按部门维度）。
     *
     * <p>ALL 放行；DEPT 查白名单；SELF <b>不放行</b>——SELF 档位下「部门对不上」
     * 与「这个人能不能看」本就不是一回事，混着判会让口径失控。
     */
    public boolean allowsDept(Long deptId) {
        if (filter.deniesAll()) {
            return false;
        }
        if (filter.unlimited()) {
            return true;
        }
        if (!filter.filterByDept()) {
            // SELF 档位：部门维度不参与判定，交由 allowsOwner 决定
            return false;
        }
        return deptId != null && filter.deptIds().contains(deptId);
    }

    /**
     * 单条数据是否允许读取（按负责人维度）。
     *
     * <p>仅 SELF 档位生效。理由同上：DEPT 档位看的是「这条数属于哪个部门」，
     * 若同时按 owner 放行，就会出现「人在 A 部门、目标挂在 B 部门，于是既能看到
     * A 部门全部目标、又能看到自己那份 B 部门目标」，边界变得无法用一句话说清。
     */
    public boolean allowsOwner(Long ownerId) {
        if (filter.deniesAll()) {
            return false;
        }
        if (filter.unlimited()) {
            return true;
        }
        if (!filter.filterByUser()) {
            return false;
        }
        return ownerId != null && ownerId.equals(filter.userId());
    }

    /** 越权读单条（部门维度）时抛异常，不静默返回空 */
    public void assertDeptReadable(Long deptId) {
        if (!allowsDept(deptId)) {
            throw new ServiceException("无权访问该目标：超出你的数据可见范围");
        }
    }

    /** 越权读单条（负责人维度）时抛异常 */
    public void assertOwnerReadable(Long ownerId) {
        if (!allowsOwner(ownerId)) {
            throw new ServiceException("无权访问该数据：不属于你的可见范围");
        }
    }

    /**
     * 列表查询的部门收窄：把调用方指定的部门与可见部门取交集。
     *
     * <p>20261010-chenweihua：四种输入组合都必须有确定结果，这是本方法存在的全部意义——
     * <ul>
     *   <li>ALL：原样返回调用方的入参（可能为 null，表示不限）；</li>
     *   <li>DEPT + 调用方指定了部门：取交集，超范围的部分被剔除；</li>
     *   <li>DEPT + 调用方没指定：用<b>全部可见部门</b>收窄，而不是「不过滤」——
     *       「不传部门」在业务上的意思是「看我能看的全部」，不是「看全部」。
     *       这两者混淆正是一次全公司数据泄露的典型成因；</li>
     *   <li>交集为空 / deniesAll：返回<b>空集合</b>而非 null。
     *       调用方据此走「查不到」分支；若返回 null 被当成「不限」，就绕过了权限。</li>
     * </ul>
     *
     * @param requestedDeptIds 调用方指定的部门，null 表示未指定
     * @param visibleDepts     可见部门的延迟提供者（避免无谓的解析开销），null 表示无可见部门
     * @return 收敛后的部门列表；空列表表示「不可能匹配到任何数据」
     */
    public List<Long> narrowDeptIds(Collection<Long> requestedDeptIds, Supplier<List<Long>> visibleDepts) {
        if (filter.deniesAll()) {
            return List.of();
        }
        if (filter.unlimited()) {
            return requestedDeptIds == null ? null : List.copyOf(requestedDeptIds);
        }
        if (!filter.filterByDept()) {
            // SELF 档位：部门维度无法表达「仅本人」，只能收窄成空集，
            // 由调用方改用 owner 维度过滤；这里返回空是刻意的，不是遗漏
            return List.of();
        }
        List<Long> visible = filter.deptIds();
        if (requestedDeptIds == null) {
            return List.copyOf(visible);
        }
        List<Long> intersection = new ArrayList<>();
        for (Long id : requestedDeptIds) {
            if (id != null && visible.contains(id)) {
                intersection.add(id);
            }
        }
        return intersection;
    }

    /** 过滤集合（内存判定，用于已取回的行） */
    public <T> List<T> retain(List<T> rows, java.util.function.Predicate<T> allowed) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        if (filter.deniesAll()) {
            return List.of();
        }
        if (filter.unlimited()) {
            return rows;
        }
        return rows.stream().filter(allowed).toList();
    }
}
