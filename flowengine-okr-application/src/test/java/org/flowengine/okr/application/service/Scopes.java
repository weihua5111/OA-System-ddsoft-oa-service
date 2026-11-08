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
        return new FixedResolver(OkrDataScopeEnum.ALL, List.of(), null, null);
    }

    /** 指定可见部门（DEPT 档位），并指定当前用户与所属部门 */
    static OkrDataScopeResolver forDept(List<Long> visibleDeptIds, Long userId, Long deptId) {
        return new FixedResolver(OkrDataScopeEnum.DEPT, visibleDeptIds, userId, deptId);
    }

    /** 仅本人（SELF 档位） */
    static OkrDataScopeResolver forUser(Long userId) {
        return new FixedResolver(OkrDataScopeEnum.SELF, List.of(), userId, null);
    }

    /**
     * DEPT 档位但解析不出部门——用于验证 deniesAll 路径。
     * 这不是「配置错误」，而是「账号未分配部门」这个真实可达的状态。
     */
    static OkrDataScopeResolver deptUnresolvable(Long userId) {
        return new FixedResolver(OkrDataScopeEnum.DEPT, List.of(), userId, null);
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

        private FixedResolver(OkrDataScopeEnum scope, List<Long> visibleDeptIds, Long userId, Long deptId) {
            super(NO_OP_DEPT_SCOPE);
            this.scope = scope;
            this.visibleDeptIds = List.copyOf(visibleDeptIds);
            this.userId = userId;
            this.deptId = deptId;
        }

        @Override
        public org.flowengine.okr.application.support.OkrDataScopeFilter resolve(OkrDataScopeEnum ignored) {
            return switch (scope) {
                case ALL -> org.flowengine.okr.application.support.OkrDataScopeFilter.all();
                case SELF -> org.flowengine.okr.application.support.OkrDataScopeFilter.self(userId);
                case DEPT -> org.flowengine.okr.application.support.OkrDataScopeFilter.dept(visibleDeptIds, userId);
            };
        }

        @Override
        public org.flowengine.okr.application.support.OkrDataScopeApplier applier(OkrDataScopeEnum ignored) {
            return new org.flowengine.okr.application.support.OkrDataScopeApplier(resolve(scope));
        }
    }

    /** 测试不查库，部门解析端口给个空实现 */
    private static final OkrDeptScopeRepository NO_OP_DEPT_SCOPE = new OkrDeptScopeRepository() {
        @Override
        public List<Long> resolveDeptIds(Long deptId) {
            return List.of();
        }

        @Override
        public Map<Long, String> mapNames(Collection<Long> deptIds) {
            return Map.of();
        }
    };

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
