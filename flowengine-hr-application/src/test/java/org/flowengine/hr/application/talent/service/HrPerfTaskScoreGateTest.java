package org.flowengine.hr.application.talent.service;

import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.hr.application.talent.cmd.HrPerfTaskCmd;
import org.flowengine.hr.application.talent.service.impl.HrPerfTaskApplicationServiceImpl;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.talent.entity.HrPerfTask;
import org.flowengine.hr.domain.talent.repository.HrPerfIndicatorRepository;
import org.flowengine.hr.domain.talent.repository.HrPerfPlanRepository;
import org.flowengine.hr.domain.talent.repository.HrPerfTaskRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B3-T6 perfTask 评分门正向对照（T3 复审 Minor）。
 * 既有 HrPerfTaskApplicationServiceImplTest 只钉死 calibrated/confirmed 终态冻结（负向），
 * 本类补正向放行防守卫误扩大突变：pending 同状态 remark 仍可改（非终态同状态分支放行）、
 * pending→selfDone 自评门放行（评分 0~100 + 明细按真源快照合并）。
 * 若把终态冻结守卫误扩大到 pending（如把同状态分支整体禁掉），本类用例必红。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrPerfTaskScoreGateTest {

    private static final Long TASK = 500L;
    private static final Long INDICATOR = 1L;

    @Mock private HrPerfTaskRepository perfTaskRepository;
    @Mock private HrPerfPlanRepository perfPlanRepository;
    @Mock private HrPerfIndicatorRepository perfIndicatorRepository;
    @Mock private HrEmployeeProjectionRepository employeeProjectionRepository;

    @InjectMocks private HrPerfTaskApplicationServiceImpl service;

    private String itemsJson(String actual, String score) {
        HrPerfTaskCmd.TaskItem row = new HrPerfTaskCmd.TaskItem();
        row.setIndicatorId(INDICATOR);
        row.setTarget(new BigDecimal("100"));
        row.setActual(new BigDecimal(actual));
        row.setScore(new BigDecimal(score));
        row.setWeight(new BigDecimal("100"));
        return JsonUtils.toJsonString(List.of(row));
    }

    private HrPerfTask pendingTask() {
        HrPerfTask task = new HrPerfTask();
        task.setId(TASK);
        task.setPlanId(1L);
        task.setUserId(1001L);
        task.setPeriod("2026-11");
        task.setStatus("pending");
        task.setGrade("");
        task.setSelfScore(BigDecimal.ZERO);
        task.setManagerScore(BigDecimal.ZERO);
        task.setItems(itemsJson("0", "0"));
        task.setRemark("原备注");
        task.setRevision(3);
        return task;
    }

    @Test
    void update_pending同状态_remark仍可改_评分冻结_非终态放行() {
        HrPerfTask exist = pendingTask();
        when(perfTaskRepository.selectById(TASK)).thenReturn(exist);
        when(perfTaskRepository.updateById(any())).thenReturn(1);
        HrPerfTaskCmd cmd = new HrPerfTaskCmd();
        cmd.setId(TASK);
        cmd.setRevision(3);
        // 不带 status：target 回落 exist.status=pending 走同状态分支（非终态须放行 remark）
        cmd.setRemark("新备注");

        service.update(cmd);

        assertEquals("新备注", exist.getRemark(), "非终态同状态 remark 可改");
        assertEquals("pending", exist.getStatus(), "同状态不改状态");
        assertEquals(BigDecimal.ZERO, exist.getSelfScore(), "同状态评分冻结（评分须走状态门分支）");
        verify(perfTaskRepository).updateById(any());
    }

    @Test
    void update_pending到selfDone_自评门放行_明细按真源快照合并() {
        HrPerfTask exist = pendingTask();
        when(perfTaskRepository.selectById(TASK)).thenReturn(exist);
        when(perfTaskRepository.updateById(any())).thenReturn(1);
        HrPerfTaskCmd cmd = new HrPerfTaskCmd();
        cmd.setId(TASK);
        cmd.setRevision(3);
        cmd.setStatus("selfDone");
        cmd.setSelfScore(new BigDecimal("90"));
        cmd.setItems(itemsJson("95", "90"));

        service.update(cmd);

        assertEquals("selfDone", exist.getStatus(), "pending→selfDone 自评门放行");
        assertEquals(new BigDecimal("90"), exist.getSelfScore());
        // 明细按真源快照行合并：入参 actual/score 落位，权重以快照为准
        List<HrPerfTaskCmd.TaskItem> merged =
                JsonUtils.parseArray(exist.getItems(), HrPerfTaskCmd.TaskItem.class);
        assertEquals(1, merged.size());
        assertEquals(0, merged.get(0).getActual().compareTo(new BigDecimal("95")));
        assertEquals(0, merged.get(0).getScore().compareTo(new BigDecimal("90")));
        assertEquals(0, merged.get(0).getWeight().compareTo(new BigDecimal("100")), "权重以真源快照为准防漂移");
        verify(perfTaskRepository).updateById(any());
    }
}