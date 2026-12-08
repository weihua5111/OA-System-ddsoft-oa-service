package org.flowengine.workflow.domain.service;

import org.flowengine.workflow.domain.model.instance.InstStepBrief;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link InstStepReconciliationService} 行为契约测试。
 *
 * <p>20261208-chenweihua：锁定双轨对账的差集语义，确保只读计算不改变任何写入路径。</p>
 */
@Tag("local")
class InstStepReconciliationServiceTest {

    private final InstStepReconciliationService service = new InstStepReconciliationService();

    @Test
    void bothSidesAligned_reportsNoDiscrepancy() {
        List<InstStepReconciliationService.TaskRef> tasks = List.of(
                new InstStepReconciliationService.TaskRef("i1", "s1"));
        List<InstStepBrief> steps = List.of(brief("i1", "审批"));

        assertTrue(service.reconcile(tasks, steps).isEmpty());
    }

    @Test
    void flowableTaskMissingStepTable_reportsFlowableOnly() {
        List<InstStepReconciliationService.TaskRef> tasks = List.of(
                new InstStepReconciliationService.TaskRef("i2", "s2"));

        List<InstStepReconciliationService.Discrepancy> result =
                service.reconcile(tasks, List.of());

        assertEquals(1, result.size());
        assertEquals(InstStepReconciliationService.DiscrepancyType.FLOWABLE_ONLY, result.get(0).getType());
        assertEquals("i2", result.get(0).getInstId());
        assertTrue(result.get(0).getFlowableStepIds().contains("s2"));
    }

    @Test
    void stepTableMissingFlowableTask_reportsStepOnly() {
        List<InstStepBrief> steps = List.of(brief("i3", "审批"));

        List<InstStepReconciliationService.Discrepancy> result =
                service.reconcile(List.of(), steps);

        assertEquals(1, result.size());
        assertEquals(InstStepReconciliationService.DiscrepancyType.STEP_ONLY, result.get(0).getType());
        assertEquals("i3", result.get(0).getInstId());
        assertTrue(result.get(0).getStepTableSteps().contains("审批"));
    }

    @Test
    void nullInputs_areTreatedAsEmpty() {
        assertTrue(service.reconcile(null, null).isEmpty());
    }

    @Test
    void blankInstIds_areIgnored() {
        List<InstStepReconciliationService.TaskRef> tasks = List.of(
                new InstStepReconciliationService.TaskRef("  ", "s1"));
        assertTrue(service.reconcile(tasks, List.of()).isEmpty());
    }

    private static InstStepBrief brief(String instId, String stepName) {
        InstStepBrief brief = new InstStepBrief();
        brief.setInstId(instId);
        brief.setStepName(stepName);
        return brief;
    }
}
