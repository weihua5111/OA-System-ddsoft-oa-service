package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.model.instance.InstStepDetail;
import org.flowengine.workflow.domain.model.instance.SubmitSnapshot;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.OpinionRepository;
import org.flowengine.workflow.domain.repository.ProcessOperateLogRepository;
import org.flowengine.workflow.domain.repository.SubmitSnapshotRepository;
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

    private final SubmitSnapshotRepository submitSnapshotRepository;
    private final InstStepQueryRepository instStepQueryRepository;
    private final OpinionRepository opinionRepository;
    private final ProcessOperateLogRepository processOperateLogRepository;
    private final ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void captureSnapshot(String instId, String taskId, String stepId, String userId, String action) {
        if (instId == null) {
            log.warn("[SubmitSnapshot] instId is null, skip");
            return;
        }
        try {
            SubmitSnapshot snap = new SubmitSnapshot();
            snap.setInstId(instId);
            snap.setTaskId(taskId);
            snap.setStepId(stepId);
            snap.setUserId(userId);
            snap.setAction(action);

            Map<String, Object> state = new LinkedHashMap<>();
            List<String> issues = new ArrayList<>();

            // 1. inst_step (core)
            List<InstStepDetail> steps = instStepQueryRepository.findByInstId(instId);
            state.put("inst_step.count", steps.size());
            long finished = steps.stream().filter(s -> s.getDealTime() != null).count();
            long pending = steps.stream().filter(s -> s.getDealTime() == null).count();
            state.put("inst_step.finished", finished);
            state.put("inst_step.pending", pending);
            if (pending == 0 && finished == 0) {
                issues.add("inst_step empty");
            }

            // 2. opinion
            var opinions = opinionRepository.findByInstId(instId);
            state.put("opinion.count", opinions == null ? 0 : opinions.size());

            // 3. operate_log
            long operateLogCount = processOperateLogRepository.countByProcessInstanceId(instId);
            state.put("operate_log.count", operateLogCount);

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
            submitSnapshotRepository.insertSnapshot(snap);

            log.info("[SubmitSnapshot] saved: instId={}, action={}, healthy={}, issues={}",
                    instId, action, snap.getHealthy(), snap.getIssues());
        } catch (Exception e) {
            log.warn("[SubmitSnapshot] capture failed (does not affect main flow): instId={}, err={}", instId, e.getMessage());
        }
    }

    public List<SubmitSnapshot> listSnapshots(String instId) {
        return submitSnapshotRepository.findByInstId(instId);
    }
}