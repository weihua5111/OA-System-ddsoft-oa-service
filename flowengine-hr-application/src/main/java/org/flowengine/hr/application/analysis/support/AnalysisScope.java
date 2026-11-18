package org.flowengine.hr.application.analysis.support;

import lombok.RequiredArgsConstructor;
import org.flowengine.hr.application.core.support.HrPermissionGate;
import org.flowengine.hr.domain.core.projection.HrDeptView;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.talent.entity.HrCandidate;
import org.flowengine.hr.domain.talent.entity.HrInterview;
import org.flowengine.hr.domain.talent.entity.HrJobPosting;
import org.flowengine.hr.domain.talent.entity.HrOffer;
import org.flowengine.hr.domain.talent.entity.HrRecruitDemand;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * 驾驶舱/报表数据权限口径（B4-T1）。
 * 20261117-chenweihua：逐字移植前端 dashboard.vue L36-83 / report.vue L26-70 冻结口径——
 * 全量管理口径 canManageAll 以 PERF_CALIBRATE 持有者近似（校准仅 hrAdmin，perf/task.vue
 * 冻结先例）；deptManager 按登录档案 deptId 以 parentId 闭包展开子树（sys_dept ancestors
 * 等价口径，HrDeptView 无 ancestors 字段），解析不到档案=空集不泄露；
 * userId 归属集合的从属集合统一按在职+离职全档案归口（离职者历史事实仍属本部门，
 * 聚合函数内部再做在职门）；候选人无部门字段，经 需求 deptId→发布单→面试/Offer postingId
 * 链路归口，未进链路者不归属任何部门。服务端无演示态，仅后台态分支。
 */
@Component("hrAnalysisScope")
@RequiredArgsConstructor
public class AnalysisScope {

    /** 全量管理近似码（perms.ts PERF_CALIBRATE，dashboard.vue L37 canManageAll 口径） */
    public static final String PERF_CALIBRATE = "hr:perf:calibrate";

    private final HrPermissionGate gate;

    /**
     * 数据权限解析结果：deptIds=null 表示全量（canManageAll）；
     * 空集表示解析不到登录档案（不泄露）；employees/userIds 为已过滤的本部门子树全档案。
     */
    public record Scope(boolean manageAll, Long managerDeptId, Set<Long> deptIds,
                        List<HrEmployeeView> employees, Set<Long> userIds) {

        /** 部门归属判定（headcounts/demands/onboardings 等自带 deptId 的集合） */
        public boolean inDept(Long deptId) {
            return deptIds == null || (deptId != null && deptIds.contains(deptId));
        }

        /** userId 归属过滤（dashboard.vue L81 byUser）：全量口径原样透传 */
        public <T> List<T> byUser(List<T> rows, Function<T, Long> userIdOf) {
            if (deptIds == null) {
                return rows;
            }
            return rows.stream().filter(r -> userIds.contains(userIdOf.apply(r))).toList();
        }
    }

    /**
     * 解析登录人数据权限：selfUserId 取登录态（无登录态=空集不泄露），
     * managerDeptId 从已取全量员工档案解析（前端 hdb.employees.find 同口径，不另发查询）。
     */
    public Scope resolve(List<HrDeptView> depts, List<HrEmployeeView> employees) {
        boolean manageAll = gate.has(PERF_CALIBRATE);
        if (manageAll) {
            Set<Long> allIds = new HashSet<>();
            for (HrEmployeeView e : employees) {
                allIds.add(e.getUserId());
            }
            return new Scope(true, null, null, employees, allIds);
        }
        Long userId = gate.currentUserId();
        HrEmployeeView self = null;
        if (userId != null) {
            for (HrEmployeeView e : employees) {
                if (userId.equals(e.getUserId())) {
                    self = e;
                    break;
                }
            }
        }
        Long managerDeptId = self == null ? null : self.getDeptId();
        Set<Long> deptIds = subtreeIds(managerDeptId, depts);
        List<HrEmployeeView> scoped = employees.stream()
                .filter(e -> e.getDeptId() != null && deptIds.contains(e.getDeptId())).toList();
        Set<Long> userIds = new HashSet<>();
        for (HrEmployeeView e : scoped) {
            userIds.add(e.getUserId());
        }
        return new Scope(false, managerDeptId, deptIds, scoped, userIds);
    }

    /**
     * 部门子树闭包（dashboard.vue L59-74 subtreeIds）：仅 parentId，迭代收编直到不动点，
     * 等价 sys_dept ancestors 口径。根 null → 空集（解析不到档案不泄露）。
     */
    public static Set<Long> subtreeIds(Long rootId, List<HrDeptView> depts) {
        Set<Long> out = new HashSet<>();
        if (rootId == null) {
            return out;
        }
        out.add(rootId);
        boolean grew = true;
        while (grew) {
            grew = false;
            for (HrDeptView d : depts) {
                if (d.getParentId() != null && out.contains(d.getParentId()) && !out.contains(d.getDeptId())) {
                    out.add(d.getDeptId());
                    grew = true;
                }
            }
        }
        return out;
    }

    /** 候选人链路归口入参（report.vue L60-70 scopedCandidates / dashboard.vue L106-130 漏斗同口径） */
    public record CandidateChainArgs(List<HrRecruitDemand> demands, List<HrJobPosting> postings,
                                     List<HrInterview> interviews, List<HrOffer> offers,
                                     List<HrCandidate> candidates) {
    }

    /**
     * 候选人经 需求→发布单→面试/Offer 链路归口本部门子树；全量口径原样透传。
     * 返回的 postingIds/interviews/offers/demands 过滤由调用方按同一链路自行投影
     * （漏斗各阶段计数需要过滤后的中间集合，见 DashboardServiceImpl）。
     */
    public List<HrCandidate> scopedCandidates(Scope scope, CandidateChainArgs args) {
        if (scope.deptIds() == null) {
            return args.candidates();
        }
        Set<Long> candIds = chainCandidateIds(scope, args);
        return args.candidates().stream().filter(c -> candIds.contains(c.getId())).toList();
    }

    /** 链路候选人 id 集：需求 deptId 子树 → 发布单 demandId → 面试/Offer postingId → candidateId */
    public Set<Long> chainCandidateIds(Scope scope, CandidateChainArgs args) {
        Set<Long> demandIds = new HashSet<>();
        for (HrRecruitDemand d : args.demands()) {
            if (scope.inDept(d.getDeptId())) {
                demandIds.add(d.getId());
            }
        }
        Set<Long> postingIds = postingIdsOf(args.postings(), demandIds);
        Set<Long> candIds = new HashSet<>();
        for (HrInterview i : args.interviews()) {
            if (postingIds.contains(i.getPostingId())) {
                candIds.add(i.getCandidateId());
            }
        }
        for (HrOffer o : args.offers()) {
            if (postingIds.contains(o.getPostingId())) {
                candIds.add(o.getCandidateId());
            }
        }
        return candIds;
    }

    /** 发布单按需求 id 集过滤（漏斗/台账共用链路中段） */
    public static Set<Long> postingIdsOf(List<HrJobPosting> postings, Set<Long> demandIds) {
        Set<Long> postingIds = new HashSet<>();
        for (HrJobPosting p : postings) {
            if (demandIds.contains(p.getDemandId())) {
                postingIds.add(p.getId());
            }
        }
        return postingIds;
    }
}
