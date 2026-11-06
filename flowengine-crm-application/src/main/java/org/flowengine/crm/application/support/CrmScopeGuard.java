package org.flowengine.crm.application.support;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;

import java.util.function.Function;

/**
 * CRM 单条操作的数据范围守卫。
 *
 * <p>【为什么存在】{@link CrmDataScopeResolver} 只作用于<b>列表查询</b>——它把归属条件写回
 * Query 对象，由 SQL 过滤。但所有按 id 的单条操作（detail / update / transfer /
 * to-public / set-key / merge / batch / convert）走的是 {@code selectById}，
 * 仓储层只过滤 {@code id + del_flag}，<b>不带任何归属条件</b>。
 * 结果是「列表看不到，直接按 id 打接口就能读能改」——典型水平越权（CWE-639）。
 * CRM 各实体还带 taxNo / bankAccount / 合同金额等敏感字段，读越权即敏感数据泄露。</p>
 *
 * <p>【口径与列表严格一致】判定条件就是 {@link CrmDataScopeResolver} 的那几种可见性：
 * <ul>
 *   <li>超管 —— 对应 {@code scope=all}；</li>
 *   <li>公海资源（{@code is_public='1'}）—— 对应 {@code scope=public}，
 *       公海口径下 owner_id 无业务意义，故对所有人可见；</li>
 *   <li>归属人是自己 —— 对应 {@code scope=mine}；</li>
 *   <li>同部门 —— 对应 {@code scope=subordinate} / {@code collaborated}
 *       （resolver 里这两种当前降级为「本部门可见」）；</li>
 *   <li>协作人（team JSON 数组含当前人）—— resolver 尚未支持 jsonb 包含查询，
 *       这里按业务语义放行，属「宽于列表」而非「宽于权限」。</li>
 * </ul>
 * 对齐列表口径是关键：口径不一致的后果不是漏洞被堵住，而是<b>列表点得进、详情 403</b>。</p>
 *
 * <p>【为什么抛 403 而不是「不存在」】越权与不存在返回同一文案会掩盖真实问题，
 * 也让前端无法区分「数据被删」与「无权查看」。本守卫明确抛 403，
 * 与 {@code MiniOfficeService.readDocument} 的既有口径一致。</p>
 *
 * <p>【为什么不放到仓储层】仓储层加归属条件会让「查不到」与「无权查」都表现为 null，
 * 调用方无法区分，且异步线程（导出任务）里本来就没有登录态——那类场景已由
 * {@link CrmLoginContext} 显式携带发起人身份。守卫放在应用层动作入口，
 * 才能既保住 403 语义，又不影响无登录态的批处理链路。</p>
 */
@Slf4j
public final class CrmScopeGuard {

    /** 标志位开启值：库内 char(1)，'1' 表示是（与 CrmDataScopeResolver 同值） */
    private static final String FLAG_ON = "1";

    private CrmScopeGuard() {
    }

    /**
     * 校验当前登录人是否有权操作该实体，无权即抛 403。
     *
     * @param entity        待校验实体，为 null 视为「不存在」
     * @param resourceLabel 出错时的中文资源名（如「客户」「线索」），用于日志与提示
     * @param idGetter      主键读取器（仅用于审计日志）
     * @param ownerIdGetter 归属人读取器
     * @param deptIdGetter  部门读取器
     * @param isPublicGetter 公海标志读取器，无公海语义的资源传 null
     * @param teamGetter    协作人 JSON 数组读取器，无协作人语义的资源传 null
     * @param <T>           实体类型
     */
    public static <T> void assertScope(T entity,
                                       String resourceLabel,
                                       Function<T, Long> idGetter,
                                       Function<T, Long> ownerIdGetter,
                                       Function<T, Long> deptIdGetter,
                                       Function<T, String> isPublicGetter,
                                       Function<T, String> teamGetter) {
        assertScope(entity, resourceLabel, idGetter, ownerIdGetter, null, deptIdGetter, isPublicGetter, teamGetter);
    }

    /**
     * 同上，多一个「受托人」放行位。
     *
     * <p>20261106-chenweihua：工单这类跨部门流转的对象，归属落在两个列上 ——
     * 发起人 creator_id 与受理人 handler_id 都算「自己人」。
     * 只认发起人会把受理人正常处理工单的链路挡掉，而受理人往往在另一个部门，
     * 部门放行也兜不住他，所以这里给一个显式的第二归属位，不把语义藏进调用方。
     *
     * @param delegateGetter 受托人读取器，无受托语义的资源传 null
     */
    public static <T> void assertScope(T entity,
                                       String resourceLabel,
                                       Function<T, Long> idGetter,
                                       Function<T, Long> ownerIdGetter,
                                       Function<T, Long> delegateGetter,
                                       Function<T, Long> deptIdGetter,
                                       Function<T, String> isPublicGetter,
                                       Function<T, String> teamGetter) {
        if (entity == null) {
            throw new ServiceException(resourceLabel + "不存在或已删除");
        }
        if (isSuperAdminSafely()) {
            return;
        }
        // 公海资源：owner_id 无业务意义，对所有人可见（与 scope=public 清掉归属过滤一致）
        if (isPublicGetter != null && FLAG_ON.equals(isPublicGetter.apply(entity))) {
            return;
        }
        Long userId = currentUserIdSafely();
        if (userId == null) {
            // 无登录态时按「恒不匹配」处理，与 CrmDataScopeResolver 的 UNKNOWN_ID 同一取向：
            // 宁可拒绝，也不要在没有身份依据时放行
            throw new ServiceException("没有权限操作该" + resourceLabel, 403);
        }
        if (ownerIdGetter != null && userId.equals(ownerIdGetter.apply(entity))) {
            return;
        }
        if (delegateGetter != null && userId.equals(delegateGetter.apply(entity))) {
            return;
        }
        Long deptId = currentDeptIdSafely();
        if (deptId != null && deptIdGetter != null && deptId.equals(deptIdGetter.apply(entity))) {
            return;
        }
        if (teamGetter != null && isTeamMember(teamGetter.apply(entity), userId)) {
            return;
        }
        // 越权尝试必须留痕：这是审计证据，出事后要能回答「谁在什么时候试图动谁的数据」
        log.warn("[CRM·数据范围] 越权操作被拒绝: resource={}, id={}, ownerId={}, deptId={}, 当前人={}",
                resourceLabel,
                idGetter == null ? null : idGetter.apply(entity),
                ownerIdGetter == null ? null : ownerIdGetter.apply(entity),
                deptIdGetter == null ? null : deptIdGetter.apply(entity),
                userId);
        throw new ServiceException("没有权限操作该" + resourceLabel, 403);
    }

    /**
     * 协作人判定：team 列是 JSON 数组字符串（初始值 {@code []}），
     * 元素形如 {@code {"userId":123,...}} 或 {@code {"id":123,...}}。
     *
     * <p>刻意<b>不做 JSON 解析</b>：协作人判定只是「宽于列表」的额外放行路径，
     * 解析失败（历史脏数据、非 JSON 文本）时必须返回 false 而不是抛异常 ——
     * 抛异常会让归属人的正常操作被一条脏数据卡死。按字符串包含 userId 判定即可，
     * 误判方向是「多放行一个恰好含该数字串的协作人」，而 id 是雪花号（19 位），
     * 与其它字段撞出子串的概率可忽略。</p>
     */
    private static boolean isTeamMember(String team, Long userId) {
        if (StringUtils.isBlank(team) || userId == null) {
            return false;
        }
        String idStr = String.valueOf(userId);
        return team.contains("\"userId\":" + idStr)
                || team.contains("\"userId\":\"" + idStr + "\"")
                || team.contains("\"id\":" + idStr)
                || team.contains("\"id\":\"" + idStr + "\"");
    }

    /**
     * 安全取登录人信息：LoginHelper 在无登录态（异步线程 / 定时任务）时会抛异常，
     * 而守卫的语义是「拿不到身份就拒绝」，不是「拿不到身份就 500」。
     * 与 {@link CrmDataScopeResolver} 内部的 try-catch 取向一致，且同样优先看
     * {@link CrmLoginContext}（导出等异步链路已把发起人身份捕获进上下文）。
     */
    private static Long currentUserIdSafely() {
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

    private static Long currentDeptIdSafely() {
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

    private static boolean isSuperAdminSafely() {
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
