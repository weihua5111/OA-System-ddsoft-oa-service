package org.flowengine.partner.application.support;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 伙伴数据范围解析（契约 01 卷 §1.6：info 及子资源 owner 档，scope=mine|dept|all）。
 *
 * <p>20261115-chenweihua：口径收敛到这一处，各应用服务只调用 {@link #resolve}，
 * 避免「主档收敛了、子资源没收敛」的分叉。与 crm 的五档不同，partner 契约只有三档：
 * <ul>
 *   <li>{@code mine} 我的：{@code owner_id = 当前登录人}（默认，不传 scope 时也是这一档）</li>
 *   <li>{@code dept} 本部门：{@code dept_id = 当前登录人部门}</li>
 *   <li>{@code all} 全部：不收敛任何归属条件，<b>仅超管可用</b>；
 *       非超管请求该档时降级为「我的」并打降级日志</li>
 * </ul>
 *
 * <p>三条贯穿全部口径的规则（与 crm 同取向）：
 * <ol>
 *   <li>调用方<b>显式传入</b>的 owner_id / dept_id 优先于口径，且不叠加收敛 ——
 *       「按部门筛」再叠「只看自己」等于空集；</li>
 *   <li>未知 scope 一律按「我的」处理 —— 宁可少给数据，也不能因为没匹配上任何分支就放出全量；</li>
 *   <li>取不到登录人时给恒不匹配的归属值（-1）—— 宁可看不到，也不要在没有身份依据时放出全量。</li>
 * </ol>
 */
@Slf4j
public final class PartnerDataScopeResolver {

    /** 我的 */
    public static final String SCOPE_MINE = "mine";

    /** 本部门 */
    public static final String SCOPE_DEPT = "dept";

    /** 全部：仅超管可用，其余降级为「我的」 */
    public static final String SCOPE_ALL = "all";

    /**
     * 取不到登录人（或部门）时的占位值：库里不存在该 id，查询结果必然为空。
     * 用 0 或 null 都等于「不过滤」，那会在无身份时放出全量数据。
     */
    private static final long UNKNOWN_ID = -1L;

    private PartnerDataScopeResolver() {
    }

    /**
     * 解析数据范围并写回查询条件。
     *
     * @param scope       前端传入的范围口径，可为空（按 mine 处理）
     * @param ownerId     归属人过滤条件的读取器
     * @param ownerSetter 归属人过滤条件的写入器
     * @param deptId      部门过滤条件的读取器
     * @param deptSetter  部门过滤条件的写入器
     */
    public static void resolve(String scope,
                               Supplier<Long> ownerId,
                               Consumer<Long> ownerSetter,
                               Supplier<Long> deptId,
                               Consumer<Long> deptSetter) {
        String effective = StringUtils.isBlank(scope) ? SCOPE_MINE : scope.trim();

        // 全部：只有超管能真的看到全量，其余降级为「我的」
        if (SCOPE_ALL.equals(effective)) {
            if (isSuperAdmin()) {
                // 显式传入的 owner_id / dept_id 不被口径清掉 ——
                // 「全部 + 按部门筛」= 该部门的全部，不是全部。
                return;
            }
            log.info("[伙伴·数据范围] scope=all 非超管不可用，降级为「我的」");
            effective = SCOPE_MINE;
        }

        // 本部门：显式条件优先，不叠加
        if (SCOPE_DEPT.equals(effective)) {
            if (ownerId.get() != null || deptId.get() != null) {
                return;
            }
            Long dept = currentDeptId();
            deptSetter.accept(dept == null ? UNKNOWN_ID : dept);
            return;
        }

        if (!SCOPE_MINE.equals(effective)) {
            log.warn("[伙伴·数据范围] 未知 scope={}，按「我的」处理", effective);
        }

        // 我的：调用方没显式指定归属人 / 部门时才收敛
        if (ownerId.get() != null || deptId.get() != null) {
            return;
        }
        Long current = currentUserId();
        ownerSetter.accept(current == null ? UNKNOWN_ID : current);
    }

    /** 当前登录人，取不到返回 null */
    private static Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    /** 当前登录人所属部门，取不到返回 null */
    private static Long currentDeptId() {
        try {
            return LoginHelper.getDeptId();
        } catch (Exception e) {
            return null;
        }
    }

    /** 是否超管，取不到登录态时按非超管处理 */
    private static boolean isSuperAdmin() {
        try {
            return LoginHelper.isSuperAdmin();
        } catch (Exception e) {
            return false;
        }
    }
}