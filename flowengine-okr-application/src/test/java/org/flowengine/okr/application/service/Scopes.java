package org.flowengine.okr.application.service;

import org.flowengine.okr.application.support.OkrDataScopeResolver;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.enums.OkrDataScopeEnum;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.flowengine.okr.domain.repository.OkrDeptScopeRepository;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 测试用数据权限构造器。
 *
 * <p>20261010-chenweihua：数据权限依赖 {@code LoginHelper} 取当前登录人，
 * 单测里没有登录上下文，直接 new {@code OkrDataScopeResolver} 会让所有
 * 查询链路都落到 {@code deniesAll}（拿不到 deptId / userId），
 * 于是一大批与本测试无关的用例会因为「查不到数据」而集体变红——
 * 那会掩盖真实失败。
 *
 * <p>这里给出两个语义明确的构造入口：{@link #permissive()} 表示
 * 「有全公司权限的人」，用于测写路径与业务逻辑；{@link #forDept} 与
 * {@link #forUser} 用于测数据权限本身。测试里看到
 * {@code Scopes.permissive()} 就知道「这条用例不打算验证权限」。
 */
final class Scopes {

    private Scopes() {
    }

    /** 全公司可见（ALL 档位）。写路径测试的常规前提 */
    static OkrDataScopeResolver permissive() {
        return new FixedResolver(OkrDataScopeEnum.ALL, List.of(), null, null, Map.of());
    }

    /** 指定可见部门（DEPT 档位），并指定当前用户与所属部门 */
    static OkrDataScopeResolver forDept(List<Long> visibleDeptIds, Long userId, Long deptId) {
        return new FixedResolver(OkrDataScopeEnum.DEPT, visibleDeptIds, userId, deptId, Map.of());
    }

    /**
     * DEPT 档位 + 完整部门树，用于测目标可见性的 {@code dept} / {@code dept_sub} 两档。
     *
     * <p>20261110-chenweihua（需求 8）：这两档要问「目标所在部门的子树里有没有我」，
     * 而上面 {@link #forDept} 只给一份扁平的可见部门白名单、子树端口是空实现，
     * 于是那两条判定永远走「不放行」分支，放大语义测不到。
     * 本方法按 {@code deptTrees} 同时给出白名单与子树，两者取自同一份映射，
     * 不会出现「白名单说有 A 部门、子树却查不到 A」这种真实环境里不存在的矛盾前提。
     *
     * @param userId    当前登录用户
     * @param deptId    当前登录人所在部门（子树的根）
     * @param deptTrees 「部门 → 本部门及下级」的固定映射
     */
    static OkrDataScopeResolver forDeptTree(Long userId, Long deptId, Map<Long, List<Long>> deptTrees) {
        return new FixedResolver(OkrDataScopeEnum.DEPT,
                deptTrees.getOrDefault(deptId, List.of()), userId, deptId, deptTrees);
    }

    /** 仅本人（SELF 档位） */
    static OkrDataScopeResolver forUser(Long userId) {
        return forUser(userId, null);
    }

    /**
     * 仅本人（SELF 档位），并指定所在部门。
     *
     * <p>20261110-chenweihua：个人视图里「仅本部门可见」的目标属于作者主动共享，
     * 要能判部门叠加，所以 SELF 也得带上 loginDeptId。
     */
    static OkrDataScopeResolver forUser(Long userId, Long deptId) {
        return new FixedResolver(OkrDataScopeEnum.SELF, List.of(), userId, deptId, Map.of());
    }

    /**
     * DEPT 档位但解析不出部门——用于验证 deniesAll 路径。
     * 这不是「配置错误」，而是「账号未分配部门」这个真实可达的状态。
     */
    static OkrDataScopeResolver deptUnresolvable(Long userId) {
        return new FixedResolver(OkrDataScopeEnum.DEPT, List.of(), userId, null, Map.of());
    }

    /**
     * 固定身份的 Resolver：绕过 LoginHelper，直接给定档位与身份。
     *
     * <p>继承真实 Resolver 并覆盖取身份的方法，保证被测代码走的是
     * 真实解析逻辑（含 deniesAll 判定），只有「当前登录人」这一项被替换。
     */
    private static final class FixedResolver extends OkrDataScopeResolver {

        private final OkrDataScopeEnum scope;
        private final List<Long> visibleDeptIds;
        private final Long userId;
        private final Long deptId;

        private FixedResolver(OkrDataScopeEnum scope, List<Long> visibleDeptIds, Long userId, Long deptId,
                              Map<Long, List<Long>> deptTrees) {
            // 20261110-chenweihua（需求 8）：子树查询走真实父类的 resolveDeptSubtree，
            // 只有端口实现被替换成给定映射，这样「递归失败返回空集合、按不放行处理」
            // 这条 fail-closed 口径仍然是真实代码在守，而不是测试自己绕开。
            super(new FixedDeptScope(deptTrees));
            this.scope = scope;
            this.visibleDeptIds = List.copyOf(visibleDeptIds);
            this.userId = userId;
            this.deptId = deptId;
        }

        @Override
        public org.flowengine.okr.application.support.OkrDataScopeFilter resolve(OkrDataScopeEnum ignored) {
            return switch (scope) {
                case ALL -> org.flowengine.okr.application.support.OkrDataScopeFilter.all();
                // DEPT / SELF 都带上 deptId 作 loginDeptId：可见性的部门两档判的是「登录人
                // 自己那个部门」，漏传就等于所有部门叠加档都不生效，测试会以为放大语义没实现
                case SELF -> org.flowengine.okr.application.support.OkrDataScopeFilter.self(userId, deptId);
                case DEPT -> org.flowengine.okr.application.support.OkrDataScopeFilter
                        .dept(visibleDeptIds, userId, deptId);
            };
        }

        @Override
        public org.flowengine.okr.application.support.OkrDataScopeApplier applier(OkrDataScopeEnum ignored) {
            return new org.flowengine.okr.application.support.OkrDataScopeApplier(resolve(scope));
        }
    }

    /**
     * 部门解析端口替身：按给定映射回答「本部门及下级」，不查库。
     *
     * <p>20261010-chenweihua：早期版本这里恒返回空集合，因为当时没有测试需要子树。
     * 空实现对 {@code forDept} 那类「白名单直接给定」的用例仍然够用（映射为空即等价于旧行为）。
     */
    private record FixedDeptScope(Map<Long, List<Long>> trees) implements OkrDeptScopeRepository {

        private FixedDeptScope {
            trees = Map.copyOf(trees);
        }

        @Override
        public List<Long> resolveDeptIds(Long deptId) {
            return deptId == null ? List.of() : trees.getOrDefault(deptId, List.of());
        }

        @Override
        public Map<Long, String> mapNames(Collection<Long> deptIds) {
            return Map.of();
        }
    }

    /**
     * 「六档可见性不参与本类命题」时的目标服务空桩。
     *
     * <p>20261110-chenweihua（审计 C5）：打卡侧的 KR 可见性改为复用
     * {@link ObjectiveApplicationService#readable} 之后，{@code CheckinApplicationService}
     * 多了这个协作者。Mockito 空桩对 {@code readable} 返回 false、对
     * {@code readableObjectiveIds} 返回空集，判定于是回落到「KR 自身部门或负责人」
     * 这条兜底路径，与注入该协作者之前各用例的语义完全一致 ——
     * 业务断言不会被悄悄变成可见性断言。真正验六档的是 ObjectiveVisibilityTest，不在这里重复。
     */
    static ObjectiveApplicationService ignoreVisibility() {
        return org.mockito.Mockito.mock(ObjectiveApplicationService.class);
    }

    /**
     * 空实现的目标仓库，供「本类不关心目标」的服务构造使用。
     *
     * <p>20261010-chenweihua：M10 接线后，多个服务需要目标仓库仅为在
     * 「KR 自身 dept 为空时回退判目标部门」这一条路径上取值。
     * 若某个测试的所有 KR 都自带 dept（或走 ALL 档位），该路径根本不会触发，
     * 这时传一个只返回 null 的仓库即可——它<strong>不能</strong>被换成
     * 「返回一个部门」的实现，否则会让权限判定悄悄走另一条分支。
     */
    static FeOkrObjectiveRepository noObjectives() {
        return new FeOkrObjectiveRepository() {
            @Override
            public FeOkrObjective selectById(Long id) {
                return null;
            }

            @Override
            public List<FeOkrObjective> selectByIds(java.util.Collection<Long> ids) {
                return List.of();
            }

            @Override
            public List<FeOkrObjective> selectByCycleId(Long cycleId) {
                return List.of();
            }

            @Override
            public List<FeOkrObjective> selectByCycleAndOwner(Long cycleId, Long ownerId) {
                return List.of();
            }

            @Override
            public List<FeOkrObjective> selectByCycleAndDept(Long cycleId,
                                                             java.util.Collection<Long> deptIds) {
                return List.of();
            }

            @Override
            public List<FeOkrObjective> selectByParentId(Long parentId) {
                return List.of();
            }

            @Override
            public org.flowengine.okr.domain.common.PageResult<FeOkrObjective> selectPage(
                    int pageNum, int pageSize, Long cycleId, Long ownerId, Long deptId,
                    String status, String keyword,
                    Long scopeUserId, java.util.Collection<Long> collaboratorObjectiveIds) {
                return org.flowengine.okr.domain.common.PageResult.empty(pageNum, pageSize);
            }

            @Override
            public Long insert(FeOkrObjective objective) {
                return objective == null ? null : objective.getId();
            }

            @Override
            public int update(FeOkrObjective objective) {
                return 1;
            }

            @Override
            public int deleteById(Long id) {
                return 1;
            }

            @Override
            public long countByCycleAndOwner(Long cycleId, Long ownerId) {
                return 0;
            }

            /**
             * 部门从目标反推，本仓库不查库自然反推不出部门；
             * 与 {@link #selectByIds} 一致返回空集，避免让「团队下拉」误以为存在任何部门。
             */
            @Override
            public List<Long> selectDistinctDeptIds() {
                return List.of();
            }
        };
    }
}
