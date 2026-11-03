package org.flowengine.crm.application.support;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * CRM 数据范围解析（契约 §2.2）。
 *
 * <p>20261026-chenweihua：口径原本散落在各应用服务里各写一遍，
 * 必然出现「客户域收敛了、订单域没收敛」这种分叉 —— 分叉在界面上表现为
 * 「某些页面能看到别人的数据，某些看不到」，极难定位。
 * 故把口径收敛到这一处，各应用服务只调用 {@link #resolve}。
 *
 * <p>五档口径（code 是前后端契约，与前端 {@code CrmScope} 一致）：
 * <ul>
 *   <li>{@code mine} 我的：{@code owner_id = 当前登录人}（默认，不传 scope 时也是这一档）</li>
 *   <li>{@code public} 公海：{@code is_public = '1'}，且**清掉归属过滤** ——
 *       公海客户的 owner_id 无意义，带着归属过滤会让公海池查不出任何数据</li>
 *   <li>{@code subordinate} 下属：{@code owner_id ∈ 当前用户下属集合}。
 *       当前项目没有部门树端口（sys_dept 未接入 CRM 模块），无法枚举下属集合，
 *       故本档退化为「本部门内可见」（按 dept_id 过滤），并在日志中标注为降级口径</li>
 *   <li>{@code collaborated} 我协作的：{@code team} 包含当前用户。
 *       jsonb 包含查询与「零裸 SQL」红线冲突，且 team 字段在部分表不存在，
 *       故本档退化为「本部门内可见」，同样标注为降级口径</li>
 *   <li>{@code all} 全部：不收敛任何归属条件，**仅超管可用**；
 *       非超管请求该档时降级为「我的」并打降级日志</li>
 * </ul>
 *
 * <p>三条贯穿全部口径的规则：
 * <ol>
 *   <li>调用方<b>显式传入</b>的 owner_id / dept_id 优先于口径 —— 主管要看下属的列表时
 *       传 owner_id 或 dept_id 即可突破「只看自己」的默认口径，数据权限不该把主管锁死。
 *       但两者都显式传入时不能叠加收敛：「按部门筛」再叠「只看自己」等于空集；</li>
 *   <li>未知 scope 一律按「我的」处理 —— 前端传了契约外的值时宁可少给数据，
 *       也不能因为没匹配上任何分支就变成「不收敛」把全量放出去；</li>
 *   <li>取不到登录人时给恒不匹配的归属值 —— 宁可看不到，也不要在没有身份依据时放出全量。</li>
 * </ol>
 */
@Slf4j
public final class CrmDataScopeResolver {

    /** 我的 */
    public static final String SCOPE_MINE = "mine";

    /** 公海 */
    public static final String SCOPE_PUBLIC = "public";

    /** 下属 */
    public static final String SCOPE_SUBORDINATE = "subordinate";

    /** 我协作的 */
    public static final String SCOPE_COLLABORATED = "collaborated";

    /** 全部：仅超管可用，其余降级为「我的」 */
    public static final String SCOPE_ALL = "all";

    /** 标志位开启值：库内 char(1)，'1' 表示是 */
    private static final String FLAG_ON = "1";

    /**
     * 取不到登录人（或部门）时的占位值：库里不存在该 id，查询结果必然为空。
     * 20261026-chenweihua：用 0 或 null 都等于「不过滤」，那会在无身份时放出全量数据。
     */
    private static final long UNKNOWN_ID = -1L;

    private CrmDataScopeResolver() {
    }

    /**
     * 解析数据范围并写回查询条件（不做特殊豁免）。
     *
     * @param scope         前端传入的范围口径，可为空（按 mine 处理）
     * @param ownerId       归属人过滤条件的读取器
     * @param ownerSetter   归属人过滤条件的写入器
     * @param deptId        部门过滤条件的读取器
     * @param deptSetter    部门过滤条件的写入器
     * @param isPublic      公海过滤条件的读取器（返回当前查询是否显式查公海），无公海语义时传 null
     * @param publicSetter  公海过滤条件的写入器，无公海语义时传 null
     * @param hasOwnerColumn 该表是否有归属列（无归属语义的资源传 false）
     * @param hasDeptColumn  该表是否有部门列
     */
    public static void resolve(String scope,
                               Supplier<Long> ownerId,
                               Consumer<Long> ownerSetter,
                               Supplier<Long> deptId,
                               Consumer<Long> deptSetter,
                               Supplier<Boolean> isPublic,
                               Consumer<Boolean> publicSetter,
                               boolean hasOwnerColumn,
                               boolean hasDeptColumn) {
        resolve(scope, ownerId, ownerSetter, deptId, deptSetter,
                isPublic, publicSetter, hasOwnerColumn, hasDeptColumn, false);
    }

    /**
     * 解析数据范围并写回查询条件。
     *
     * @param bypass 本次查询是否豁免归属收敛（如「按客户查看该客户下的全部联系人」——
     *               这种场景的归属不归当前人，收敛了反而看不到业务全貌）
     */
    public static void resolve(String scope,
                               Supplier<Long> ownerId,
                               Consumer<Long> ownerSetter,
                               Supplier<Long> deptId,
                               Consumer<Long> deptSetter,
                               Supplier<Boolean> isPublic,
                               Consumer<Boolean> publicSetter,
                               boolean hasOwnerColumn,
                               boolean hasDeptColumn,
                               boolean bypass) {
        if (bypass) {
            return;
        }

        String effective = StringUtils.isBlank(scope) ? SCOPE_MINE : scope.trim();

        // 全部：只有超管能真的看到全量，其余降级为「我的」
        if (SCOPE_ALL.equals(effective)) {
            if (isSuperAdmin()) {
                // 20261031-chenweihua（BP-11）：**显式传入的 owner_id / dept_id 不被口径清掉** ——
                // 「全部 + 按部门筛」= 该部门的全部，不是全部。
                // 口径自己收敛的条件要清，显式筛出来的要留着（与本类规则第一条一致）。
                if (ownerId.get() == null) {
                    ownerSetter.accept(null);
                }
                if (deptId.get() == null) {
                    deptSetter.accept(null);
                }
                return;
            }
            log.info("[CMR·数据范围] scope=all 非超管不可用，降级为「我的」");
            effective = SCOPE_MINE;
        }

        // 公海：清掉归属过滤，否则公海池恒空
        if (SCOPE_PUBLIC.equals(effective)) {
            clearOwnerAndDept(ownerSetter, deptSetter);
            if (isPublic != null && publicSetter != null && !Boolean.TRUE.equals(isPublic.get())) {
                publicSetter.accept(Boolean.TRUE);
            }
            return;
        }

        // 显式查公海（前端在公海页直接带 isPublic=1，没带 scope）：同样清掉归属过滤
        if (isPublic != null && Boolean.TRUE.equals(isPublic.get())) {
            clearOwnerAndDept(ownerSetter, deptSetter);
            return;
        }

        // 下属 / 我协作的：降级为本部门可见
        if (SCOPE_SUBORDINATE.equals(effective) || SCOPE_COLLABORATED.equals(effective)) {
            if (hasOwnerColumn) {
                ownerSetter.accept(null);
            }
            if (hasDeptColumn && deptId.get() == null) {
                Long dept = currentDeptId();
                deptSetter.accept(dept == null ? UNKNOWN_ID : dept);
            }
            log.info("[CMR·数据范围] scope={} 降级为本部门可见（部门树端口与 jsonb 包含查询本轮未具备）", effective);
            return;
        }

        // 我的：调用方没显式指定归属人 / 部门时才收敛
        boolean ownerSpecified = ownerId.get() != null;
        boolean deptSpecified = deptId.get() != null;
        if (ownerSpecified || deptSpecified) {
            // 显式条件优先，且不叠加收敛：叠加会把「按部门筛」变成「我的 ∩ 该部门」= 空集
            return;
        }
        if (hasOwnerColumn) {
            Long current = currentUserId();
            ownerSetter.accept(current == null ? UNKNOWN_ID : current);
        }
    }

    /** 清掉归属与部门过滤 */
    private static void clearOwnerAndDept(Consumer<Long> ownerSetter, Consumer<Long> deptSetter) {
        if (ownerSetter != null) {
            ownerSetter.accept(null);
        }
        if (deptSetter != null) {
            deptSetter.accept(null);
        }
    }

    /** 当前登录人，取不到返回 null */
    private static Long currentUserId() {
        // 20261026-chenweihua：异步任务线程里没有 Sa-Token 登录态，
        // 但导出任务已经把发起人的身份捕获成上下文带过来了 —— 先看上下文再看登录态，
        // 否则异步线程里的取数会收敛到「恒不匹配的归属值」，导出的文件是空的。
        CrmLoginContext context = CrmLoginContext.current();
        if (context != null) {
            return context.getUserId();
        }
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    /** 当前登录人所属部门，取不到返回 null */
    private static Long currentDeptId() {
        CrmLoginContext context = CrmLoginContext.current();
        if (context != null) {
            return context.getDeptId();
        }
        try {
            return LoginHelper.getDeptId();
        } catch (Exception e) {
            return null;
        }
    }

    /** 是否超管，取不到登录态时按非超管处理 */
    private static boolean isSuperAdmin() {
        CrmLoginContext context = CrmLoginContext.current();
        if (context != null) {
            return context.isSuperAdmin();
        }
        try {
            return LoginHelper.isSuperAdmin();
        } catch (Exception e) {
            return false;
        }
    }
}
