package org.flowengine.okr.application.support;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.okr.domain.enums.OkrDataScopeEnum;
import org.flowengine.okr.domain.repository.OkrDeptScopeRepository;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * OKR 数据权限解析器（应用层，方案 §4 M10「自建 sys_dept 数据权限」）。
 *
 * <p>20261010-chenweihua：与 reservation 域的 ReservationDataScopeResolver 同构，
 * 同样把「当前登录人」翻译成可下推到 SQL 的过滤条件。
 *
 * <p><b>取不到登录人时的口径</b>：一律按最严处理，结果是<b>查不到任何数据</b>
 * 而不是查到全部。免登链路与定时任务不应走本方法；一旦被误用，
 * 宁可看到空列表也不要看到越权数据。
 *
 * <p><b>为什么不做成 AOP 注解自动注入过滤条件</b>：OKR 的查询口径差异极大——
 * 公开墙要 ALL、个人清单要 SELF、部门看板要 DEPT，同一个接口还可能根据
 * 「是不是自己的目标」给不同档位。注解只能表达一种固定档位，
 * 反而会逼着人在注解上开各种例外，最后没人说得清某接口到底什么口径。
 * 显式调用 + 每个调用点都能被 grep 出来，对这个规模更合适。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OkrDataScopeResolver {

    private final OkrDeptScopeRepository deptScopeRepository;

    /**
     * 按指定档位解析过滤条件。
     *
     * @param scope 数据权限档位；为 null 回落 DEPT
     * @return 过滤条件；可能是 deniesAll 状态（调用方必须先判）
     */
    public OkrDataScopeFilter resolve(OkrDataScopeEnum scope) {
        OkrDataScopeEnum effective = scope == null ? OkrDataScopeEnum.DEPT : scope;
        Long userId = currentUserId();
        return switch (effective) {
            case ALL -> OkrDataScopeFilter.all();
            // SELF 不参与超管放行：「我的目标 / 我的待办」按身份收敛，与权限档位无关。
            // 20261110-chenweihua：仍带上 loginDeptId —— 个人视图里「仅本部门可见」的目标
            // 属于作者主动共享，不该因为视角切到「我的」就看不见（切视角是收敛管辖，不是屏蔽共享）。
            case SELF -> OkrDataScopeFilter.self(userId, currentDeptId());
            case DEPT -> resolveDeptFilter(userId);
        };
    }

    /**
     * DEPT 档位：超管显式放行，其余按本部门及下级。
     *
     * <p>20261106-chenweihua：与 reservation 域 {@code ReservationDataScopeResolver.resolveForAdminList}
     * 同构补齐超管分支。此前缺这一分支，超管打开 OKR 台账会被自己所在部门再切一刀，
     * 而验收/演示用的恰恰是超管账号，界面呈现成空列表，看起来像「数据丢了」。
     *
     * <p><b>放行只认 {@code isSuperAdmin()}，不给「拿不到部门」兜底成 ALL</b>：
     * 那种 fail-open 会让任何缺部门归属的登录身份都看到全量数据，正是本类注释里点名的越权来源。
     * 取不到部门时保持 DEPT + 空集合，由 {@link OkrDataScopeFilter#deniesAll()} 落成空结果。
     */
    private OkrDataScopeFilter resolveDeptFilter(Long userId) {
        if (currentIsSuperAdmin()) {
            return OkrDataScopeFilter.all();
        }
        // loginDeptId 与 deptIds 都要取自同一个 currentDeptId()：分别取两次会在
        // 「刚调岗」的会话上取到两个不同的部门，判定时子树和根就对不上了
        Long loginDeptId = currentDeptId();
        return OkrDataScopeFilter.dept(resolveDeptIds(loginDeptId), userId, loginDeptId);
    }

    /**
     * 取某个部门及其<b>全部下级</b>（目标可见性 dept_sub 档判定用）。
     *
     * <p>20261110-chenweihua：与私有 {@link #resolveDeptIds} 是同一个递归，这里只是把它开成公开方法，
     * 让应用服务能问「目标所在部门的子树里有没有我」。
     * 之所以由 Resolver 代问而不是让服务直接注入 {@code OkrDeptScopeRepository}：
     * 部门递归的「拿不到会话就返回空、按不放行处理」这条口径只有一处实现，
     * 多开一个入口就多一处会忘记 fail-closed 的地方。
     *
     * <p><b>调用方必须自己按 distinct deptId 做请求内缓存</b>：一个周期的目标里
     * 通常只有几个不同的归属部门，逐行递归查库会把列表接口做成 N+1。
     *
     * @param deptId 目标归属部门，null 返回空集合（调用方据此判不放行）
     */
    public List<Long> resolveDeptSubtree(Long deptId) {
        return resolveDeptIds(deptId);
    }

    /**
     * 默认档位：本部门及下级。
     *
     * <p>20261010-chenweihua：这是绝大多数列表页该用的口径——
     * 比 ALL 安全（拦住跨部门窥视），比 SELF 实用（OKR 天然是团队级的东西）。
     */
    public OkrDataScopeFilter resolveDefault() {
        return resolve(OkrDataScopeEnum.DEPT);
    }

    /** 公开墙 / 公司级看板：全公司可见 */
    public OkrDataScopeFilter resolvePublic() {
        return resolve(OkrDataScopeEnum.ALL);
    }

    /** 我的目标 / 我的 KR：仅本人负责 */
    public OkrDataScopeFilter resolveSelf() {
        return resolve(OkrDataScopeEnum.SELF);
    }

    /**
     * 直接返回可用的应用点（推荐给查询链路使用）。
     *
     * <p>20261010-chenweihua：业务侧注入本 Resolver 后调这几个方法即可，
     * 不必自己 new Applier，也不必记「先判 deniesAll 再过滤」的顺序——
     * 顺序搞错正是越权的主要来源。把顺序封进 Applier。
     */
    public OkrDataScopeApplier applier(OkrDataScopeEnum scope) {
        return new OkrDataScopeApplier(resolve(scope));
    }

    /** 默认档位（本部门及下级）的应用点 */
    public OkrDataScopeApplier applierDefault() {
        return applier(OkrDataScopeEnum.DEPT);
    }

    /**
     * 显式申请全公司口径的应用点。
     *
     * <p>20261010-chenweihua：<b>命名刻意啰嗦</b>。ALL 是唯一会放开跨部门可见性的档位，
     * 每个调用点都应当在 code review 时被单独讨论；叫 {@code applierPublic()} 而不是
     * 给 {@code applier(null)} 一个默认全放行的语义，就是为了让调用点必须被 grep 出来。
     */
    public OkrDataScopeApplier applierPublic() {
        return applier(OkrDataScopeEnum.ALL);
    }

    /** 仅本人的应用点 */
    public OkrDataScopeApplier applierSelf() {
        return applier(OkrDataScopeEnum.SELF);
    }

    /**
     * 取当前登录人所在的部门及其全部下级。
     *
     * <p>20261010-chenweihua：部门取自登录会话而不是查库——
     * 登录人的部门是会话的一部分，每次查询都回查 sys_user 既慢又可能
     * 与登录时的上下文不一致（例如用户刚被调岗但 token 未刷新）。
     */
    private List<Long> resolveDeptIds(Long deptId) {
        if (deptId == null) {
            return List.of();
        }
        return deptScopeRepository.resolveDeptIds(deptId);
    }

    private boolean currentIsSuperAdmin() {
        try {
            return LoginHelper.isSuperAdmin();
        } catch (Exception e) {
            // 免登 / 定时任务场景拿不到会话，按「不是超管」处理：宁可少放行，不可多放行
            return false;
        }
    }

    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            // 免登 / 定时任务场景：拿不到就返回 null，由 Filter 判定为 deniesAll
            return null;
        }
    }

    private Long currentDeptId() {
        try {
            return LoginHelper.getDeptId();
        } catch (Exception e) {
            return null;
        }
    }
}
