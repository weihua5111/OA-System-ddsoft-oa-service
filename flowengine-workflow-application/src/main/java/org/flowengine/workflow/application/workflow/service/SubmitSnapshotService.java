package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessOperateLogMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.SubmitSnapshotMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.SubmitSnapshotPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20260731: flow submit snapshot collector.
 * Used to audit "why step bar doesn't update".
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SubmitSnapshotService {

    private final SubmitSnapshotMapper snapshotMapper;
    private final InstStepMapper instStepMapper;
    private final OpinionMapper opinionMapper;
    private final ProcessOperateLogMapper processOperateLogMapper;
    private final ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void captureSnapshot(String instId, String taskId, String stepId, String userId, String action) {
        if (instId == null) {
            log.warn("[SubmitSnapshot] instId is null, skip");
            return;
        }
        try {
            SubmitSnapshotPO snap = new SubmitSnapshotPO();
            snap.setInstId(instId);
            snap.setTaskId(taskId);
            snap.setStepId(stepId);
            snap.setUserId(userId);
            snap.setAction(action);

            Map<String, Object> state = new LinkedHashMap<>();
            List<String> issues = new ArrayList<>();

            // 1. inst_step (core)
            List<InstStepPO> steps = instStepMapper.selectByInstId(instId);
            state.put("inst_step.count", steps.size());
            long finished = steps.stream().filter(s -> s.getDealTime() != null).count();
            long pending = steps.stream().filter(s -> s.getDealTime() == null).count();
            state.put("inst_step.finished", finished);
            state.put("inst_step.pending", pending);
            if (pending == 0 && finished == 0) {
                issues.add("inst_step empty");
            }

            // 2. opinion
            var opinions = opinionMapper.selectByInstId(instId);
            state.put("opinion.count", opinions == null ? 0 : opinions.size());

            // 3. operate_log
            var logs = processOperateLogMapper.selectByProcessInstanceId(instId);
            state.put("operate_log.count", logs == null ? 0 : logs.size());

            // 4. check current step deal_time
            if (stepId != null) {
                boolean currentStepHasDealTime = steps.stream()
                        .anyMatch(s -> stepId.equals(s.getStepId()) && s.getDealTime() != null);
                if (!currentStepHasDealTime) {
                    issues.add("current step [" + stepId + "] missing deal_time");
                }
            }

            snap.setAfterJson(objectMapper.writeValueAsString(state));
            snap.setHealthy(issues.isEmpty());
            snap.setIssues(String.join("; ", issues));
            snapshotMapper.insertSnapshot(snap);

            log.info("[SubmitSnapshot] saved: instId={}, action={}, healthy={}, issues={}",
                    instId, action, snap.getHealthy(), snap.getIssues());
        } catch (Exception e) {
            log.warn("[SubmitSnapshot] capture failed (does not affect main flow): instId={}, err={}", instId, e.getMessage());
        }
    }

    public List<SubmitSnapshotPO> listSnapshots(String instId) {
        return snapshotMapper.selectByInstId(instId);
    }
}