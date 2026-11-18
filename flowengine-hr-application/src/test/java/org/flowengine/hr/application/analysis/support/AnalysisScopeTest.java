package org.flowengine.hr.application.analysis.support;

import org.flowengine.hr.application.core.support.HrPermissionGate;
import org.flowengine.hr.domain.core.projection.HrDeptView;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.talent.entity.HrCandidate;
import org.flowengine.hr.domain.talent.entity.HrInterview;
import org.flowengine.hr.domain.talent.entity.HrJobPosting;
import org.flowengine.hr.domain.talent.entity.HrOffer;
import org.flowengine.hr.domain.talent.entity.HrRecruitDemand;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B4-T1 数据权限子树口径钉死（逐字对照前端 dashboard.vue L36-83 /
 * report.vue L26-70：canManageAll=PERF_CALIBRATE 持有者、parentId 闭包子树、
 * 解析不到档案=空集不泄露、byUser 全档案归口、候选人需求→发布单→面试/Offer 链路归口）。
 * 把子树误判成全量/把空集误判成全量/链路归口漏段，本类对应用例必红。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class AnalysisScopeTest {

    @Mock
    private HrPermissionGate gate;

    private static HrDeptView dept(long id, Long parentId) {
        HrDeptView d = new HrDeptView();
        d.setDeptId(id);
        d.setParentId(parentId);
        d.setDeptName("D" + id);
        return d;
    }

    private static HrEmployeeView emp(long id, Long deptId, String status) {
        HrEmployeeView e = new HrEmployeeView();
        e.setUserId(id);
        e.setDeptId(deptId);
        e.setEmpStatus(status);
        return e;
    }

    /** 部门树：1(根)→10→100(孙)、10→101、11(兄弟)；员工分布各层 */
    private static List<HrDeptView> tree() {
        return List.of(dept(1, 0L), dept(10, 1L), dept(100, 10L), dept(101, 10L), dept(11, 1L));
    }

    @Test
    void resolve_持校准码全量口径_deptIds为null原样透传() {
        when(gate.has(AnalysisScope.PERF_CALIBRATE)).thenReturn(true);
        AnalysisScope scope = new AnalysisScope(gate);
        List<HrEmployeeView> employees = List.of(emp(1, 10L, "regular"), emp(2, 11L, "left"));
        AnalysisScope.Scope s = scope.resolve(tree(), employees);
        assertTrue(s.manageAll());
        assertNull(s.deptIds());
        assertEquals(employees, s.employees());
        assertTrue(s.inDept(999L), "全量口径任意部门归属");
        assertEquals(List.of("a"), s.byUser(List.of("a"), x -> 999L), "全量 byUser 原样透传");
    }

    @Test
    void resolve_deptManager子树闭包含孙层_兄弟部门排除() {
        when(gate.has(AnalysisScope.PERF_CALIBRATE)).thenReturn(false);
        when(gate.currentUserId()).thenReturn(1L);
        AnalysisScope scope = new AnalysisScope(gate);
        AnalysisScope.Scope s = scope.resolve(tree(),
                List.of(emp(1, 10L, "regular"), emp(2, 100L, "regular"), emp(3, 101L, "left"),
                        emp(4, 11L, "regular"), emp(5, 1L, "regular")));
        assertFalse(s.manageAll());
        assertEquals(10L, s.managerDeptId());
        assertEquals(Set.of(10L, 100L, 101L), s.deptIds(), "parentId 闭包收编孙层，兄弟/父层不入");
        assertEquals(List.of(1L, 2L, 3L), s.employees().stream().map(HrEmployeeView::getUserId).toList(),
                "离职者历史事实仍属本部门（全档案归口）");
        assertFalse(s.inDept(11L));
        assertTrue(s.inDept(100L));
    }

    @Test
    void resolve_解析不到登录档案_空集不泄露() {
        when(gate.has(AnalysisScope.PERF_CALIBRATE)).thenReturn(false);
        when(gate.currentUserId()).thenReturn(999L);
        AnalysisScope scope = new AnalysisScope(gate);
        AnalysisScope.Scope s = scope.resolve(tree(), List.of(emp(1, 10L, "regular")));
        assertNull(s.managerDeptId());
        assertTrue(s.deptIds().isEmpty());
        assertTrue(s.employees().isEmpty(), "空集不泄露任何员工");
        assertFalse(s.inDept(10L));
    }

    @Test
    void resolve_无登录态_空集不泄露() {
        when(gate.has(AnalysisScope.PERF_CALIBRATE)).thenReturn(false);
        when(gate.currentUserId()).thenReturn(null);
        AnalysisScope scope = new AnalysisScope(gate);
        AnalysisScope.Scope s = scope.resolve(tree(), List.of(emp(1, 10L, "regular")));
        assertTrue(s.deptIds().isEmpty());
        assertTrue(s.employees().isEmpty());
    }

    @Test
    void subtreeIds_根null空集_环状parentId不死循环() {
        assertTrue(AnalysisScope.subtreeIds(null, tree()).isEmpty());
        // 环状脏数据（20→21→20）：out.contains 守卫保证不动点收敛不死循环
        List<HrDeptView> cyclic = List.of(dept(20, 21L), dept(21, 20L));
        assertEquals(Set.of(20L, 21L), AnalysisScope.subtreeIds(20L, cyclic));
    }

    @Test
    void byUser_子树口径按userId归口_离职者事实保留() {
        when(gate.has(AnalysisScope.PERF_CALIBRATE)).thenReturn(false);
        when(gate.currentUserId()).thenReturn(1L);
        AnalysisScope scope = new AnalysisScope(gate);
        AnalysisScope.Scope s = scope.resolve(tree(),
                List.of(emp(1, 10L, "regular"), emp(3, 101L, "left"), emp(4, 11L, "regular")));
        record Row(long userId) {
        }
        List<Row> rows = List.of(new Row(1), new Row(3), new Row(4), new Row(999));
        assertEquals(List.of(1L, 3L), s.byUser(rows, Row::userId).stream().map(Row::userId).toList(),
                "离职者(3)事实保留，兄弟部门(4)与悬空(999)排除");
    }

    @Test
    void scopedCandidates_链路归口_未进链路者不归属_全量透传() {
        when(gate.has(AnalysisScope.PERF_CALIBRATE)).thenReturn(false);
        when(gate.currentUserId()).thenReturn(1L);
        AnalysisScope scope = new AnalysisScope(gate);
        AnalysisScope.Scope s = scope.resolve(tree(), List.of(emp(1, 10L, "regular")));
        HrRecruitDemand inDept = new HrRecruitDemand();
        inDept.setId(50L);
        inDept.setDeptId(100L);
        HrRecruitDemand outDept = new HrRecruitDemand();
        outDept.setId(51L);
        outDept.setDeptId(11L);
        HrJobPosting posting = new HrJobPosting();
        posting.setId(60L);
        posting.setDemandId(50L);
        HrJobPosting outPosting = new HrJobPosting();
        outPosting.setId(61L);
        outPosting.setDemandId(51L);
        HrInterview interview = new HrInterview();
        interview.setPostingId(60L);
        interview.setCandidateId(70L);
        HrOffer offer = new HrOffer();
        offer.setPostingId(60L);
        offer.setCandidateId(71L);
        HrInterview outInterview = new HrInterview();
        outInterview.setPostingId(61L);
        outInterview.setCandidateId(72L);
        HrCandidate c70 = new HrCandidate();
        c70.setId(70L);
        HrCandidate c71 = new HrCandidate();
        c71.setId(71L);
        HrCandidate c72 = new HrCandidate();
        c72.setId(72L);
        HrCandidate loose = new HrCandidate();
        loose.setId(73L);
        AnalysisScope.CandidateChainArgs args = new AnalysisScope.CandidateChainArgs(
                List.of(inDept, outDept), List.of(posting, outPosting),
                List.of(interview, outInterview), List.of(offer), List.of(c70, c71, c72, loose));
        assertEquals(List.of(70L, 71L), scope.scopedCandidates(s, args).stream().map(HrCandidate::getId).toList(),
                "面试/Offer 链路归口；兄弟部门链路与未进链路者排除");
    }
}
