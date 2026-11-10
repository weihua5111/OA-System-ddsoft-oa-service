package org.flowengine.okr.application.support;

import org.flowengine.common.core.domain.dto.UserDTO;
import org.flowengine.common.core.service.UserService;
import org.flowengine.okr.domain.entity.FeOkrPlan;
import org.flowengine.okr.domain.entity.FeOkrTaskLink;
import org.flowengine.okr.domain.repository.FeOkrPlanRepository;
import org.flowengine.okr.domain.repository.FeOkrTaskLinkRepository;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 计划层的空桩装置。
 *
 * <p>开发时间：2026-11-10 作者：chenweihua
 *
 * <p><b>为什么需要它</b>：五级结构给 {@code TaskLinkApplicationService} 与
 * {@code CheckinApplicationService} 各加了一个计划相关依赖，而这批既有单测是手写构造
 * （不走 Spring），每个构造点都要多传实参。让各处各写一份匿名实现，
 * 会把同一个空壳抄五六遍——抄出来的版本还会在「countByKrId 到底返回 0 还是抛异常」上各写各的。
 *
 * <p><b>本装置的语义是「这个 KR 还没上计划层」</b>：读一律空、计数一律 0、写成功但不留痕。
 * 于是既有的关联/打卡用例一行断言都不用改——它们本来测的就不是计划。
 * 真要验证计划行为，请在 {@code PlanApplicationServiceTest} 里用会记录写入的内存桩。
 */
public final class OkrTestPlanRepos {

    private OkrTestPlanRepos() {
    }

    /** 无计划：{@code countByKrId} 恒 0，打卡侧「有计划才要求选计划」那条校验因此不会触发 */
    public static FeOkrPlanRepository noPlans() {
        return new FeOkrPlanRepository() {
            @Override
            public Long save(FeOkrPlan plan) {
                return plan == null ? null : plan.getId();
            }

            @Override
            public int update(FeOkrPlan plan) {
                return 0;
            }

            @Override
            public FeOkrPlan findById(Long id) {
                return null;
            }

            @Override
            public List<FeOkrPlan> listByKrId(Long krId) {
                return List.of();
            }

            @Override
            public List<FeOkrPlan> listByKrIds(Collection<Long> krIds) {
                return List.of();
            }

            @Override
            public int removeById(Long id) {
                return 0;
            }

            @Override
            public int countByKrId(Long krId) {
                return 0;
            }
        };
    }

    /** 无任务关联：打卡校验「给了任务就必须已关联到 KR」时查不到关联行，故只用于不提供任务的用例 */
    public static FeOkrTaskLinkRepository noLinks() {
        return new FeOkrTaskLinkRepository() {
            @Override
            public FeOkrTaskLink selectById(Long id) {
                return null;
            }

            @Override
            public List<FeOkrTaskLink> selectByKeyResultId(Long keyResultId) {
                return List.of();
            }

            @Override
            public List<FeOkrTaskLink> selectByKeyResultIds(Collection<Long> keyResultIds) {
                return List.of();
            }

            @Override
            public List<FeOkrTaskLink> selectByTaskId(Long taskId) {
                return List.of();
            }

            @Override
            public List<FeOkrTaskLink> selectByCycleId(Long cycleId) {
                return List.of();
            }

            @Override
            public FeOkrTaskLink selectByKrAndTask(Long keyResultId, Long taskId) {
                return null;
            }

            @Override
            public Long insert(FeOkrTaskLink link) {
                return link == null ? null : link.getId();
            }

            @Override
            public int update(FeOkrTaskLink link) {
                return 0;
            }

            @Override
            public int deleteById(Long id) {
                return 0;
            }

            @Override
            public int deleteByKrAndTask(Long keyResultId, Long taskId) {
                return 0;
            }
        };
    }

    /**
     * 无人名服务：所有 id 都翻译不出姓名。
     *
     * <p>刻意返回空 Map 而不是抛异常——树上的 {@code ownerName} 缺位时前端退回显示 id，
     * 这是既有契约；桩要是抛异常，用例就会在断言业务行为之前先被装置绊倒。
     */
    public static UserService noUsers() {
        return new UserService() {
            @Override
            public String selectUserNameById(Long userId) {
                return null;
            }

            @Override
            public String selectNicknameById(Long userId) {
                return null;
            }

            @Override
            public String selectNicknameByIds(String userIds) {
                return null;
            }

            @Override
            public String selectPhonenumberById(Long userId) {
                return null;
            }

            @Override
            public String selectEmailById(Long userId) {
                return null;
            }

            @Override
            public List<UserDTO> selectListByIds(List<Long> userIds) {
                return List.of();
            }

            @Override
            public List<Long> selectUserIdsByRoleIds(List<Long> roleIds) {
                return List.of();
            }

            @Override
            public List<UserDTO> selectUsersByRoleIds(List<Long> roleIds) {
                return List.of();
            }

            @Override
            public List<UserDTO> selectUsersByDeptIds(List<Long> deptIds) {
                return List.of();
            }

            @Override
            public List<UserDTO> selectUsersByPostIds(List<Long> postIds) {
                return List.of();
            }

            @Override
            public Map<Long, String> selectUserNicksByIds(List<Long> userIds) {
                return Map.of();
            }
        };
    }
}
