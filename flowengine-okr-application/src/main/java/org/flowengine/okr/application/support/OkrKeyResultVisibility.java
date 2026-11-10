package org.flowengine.okr.application.support;

import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * KR 级可见性判据：<b>所属目标可读</b> 或 <b>KR 自身兜底（部门 / 负责人）</b>。
 *
 * <p>20261110-chenweihua（审计 C5 → C10）：这个判据原先在打卡、计划、任务关联、KR 四个服务里
 * 各写了一份，其中打卡与计划在需求 8 后已改用目标的<b>六档</b>可见性，
 * 但任务关联与 KR 侧仍是旧三判据（公开墙 / 部门 / 负责人）。
 * 结果是同一条 KR：执行清单（走计划侧口径）看得见，点进详情 403、给它挂任务被拒。
 * 判据收敛到这一处，六个读/写入口共用，<strong>只允许在这里演化</strong>。
 *
 * <p>「目标是否可读」由调用方以 {@link Predicate} 传入，本类不关心六档具体怎么判
 * （那是 {@code ObjectiveApplicationService.readableBy} 的职责），
 * 也不查库：父目标由调用方按 {@link Function} 提供，批量路径传内存 Map、
 * 单条路径传 {@code repository::selectById}。这样共享判据不绑取数方式，
 * 批量路径仍然只有固定的几条 SQL，不会因为「复用判定」退化成 N+1。
 */
public final class OkrKeyResultVisibility {

    private OkrKeyResultVisibility() {
    }

    /**
     * 单条 KR 是否可见。
     *
     * @param keyResult       待判定的 KR；为 null 视为不可读
     * @param parentObjective 该 KR 的父目标；可为 null（目标被删或 KR 未挂目标）
     * @param parentReadable  「目标可读」的判据，由调用方注入（六档实现）
     * @param scope           当前用户的数据范围
     * @return true=可见
     */
    public static boolean readable(FeOkrKeyResult keyResult, FeOkrObjective parentObjective,
                                   Predicate<FeOkrObjective> parentReadable, OkrDataScopeApplier scope) {
        if (keyResult == null || scope.deniesAll()) {
            return false;
        }
        // 目标可读 ⇒ 其下 KR 可见（六档：公司 / 公开墙 / 指定成员 / 部门 / 私有 / 协作人）
        if (parentObjective != null && parentReadable.test(parentObjective)) {
            return true;
        }
        return fallbackAllowed(keyResult, parentObjective, scope);
    }

    /**
     * 批量筛选可见 KR，<b>保持入参顺序</b>，调用方可直接拿去分页或装配。
     *
     * <p>共享取数（父目标、可读目标集合）由调用方在外部一次做完，再以下面两个函数参数复用：
     * {@code parentResolver} 一般是 {@code map::get}，{@code parentReadable} 一般是
     * {@code readableObjectiveIds::contains}。因此本方法本身不产生任何 SQL。
     *
     * @param keyResults     已在手的 KR 集合（本方法不再查 KR 表）；null 元素按不可读跳过
     * @param parentResolver 由 objectiveId 取父目标，取不到返回 null
     * @param parentReadable 「目标可读」的判据，由调用方注入（六档实现）
     * @param scope          当前用户的数据范围
     * @return 可见的 KR 列表；入参为空或范围拒绝一切时返回空列表
     */
    public static List<FeOkrKeyResult> filterReadable(Collection<FeOkrKeyResult> keyResults,
                                                     Function<Long, FeOkrObjective> parentResolver,
                                                     Predicate<FeOkrObjective> parentReadable,
                                                     OkrDataScopeApplier scope) {
        if (keyResults == null || keyResults.isEmpty() || scope.deniesAll()) {
            return List.of();
        }
        return keyResults.stream()
                .filter(Objects::nonNull)
                .filter(keyResult -> readable(keyResult,
                        keyResult.getObjectiveId() == null ? null : parentResolver.apply(keyResult.getObjectiveId()),
                        parentReadable, scope))
                .toList();
    }

    /**
     * KR 自身兜底：部门命中（KR 未挂部门时回退所属目标部门）或负责人是本人。
     *
     * <p>目标不可读时仍放行，是需求里的既有语义：KR 可以比目标更宽
     * （例如按部门挂的协同 KR，目标私有但 KR 要交给本部门执行）。
     */
    private static boolean fallbackAllowed(FeOkrKeyResult keyResult, FeOkrObjective parentObjective,
                                           OkrDataScopeApplier scope) {
        Long effectiveDeptId = keyResult.getDeptId() != null
                ? keyResult.getDeptId()
                : parentObjective == null ? null : parentObjective.getDeptId();
        return scope.allowsDept(effectiveDeptId) || scope.allowsOwner(keyResult.getOwnerId());
    }
}
