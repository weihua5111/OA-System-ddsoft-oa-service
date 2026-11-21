package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.CcSaveRequest;
import org.flowengine.workflow.domain.model.instance.EndEventCc;
import org.flowengine.workflow.domain.model.instance.StartEventCc;
import org.flowengine.workflow.domain.repository.EndEventCcRepository;
import org.flowengine.workflow.domain.repository.StartEventCcRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程事件抄送应用服务（开始事件 / 结束事件）
 *
 * <p>20260723-新增：流程定义里"开始事件"和"结束事件"也可以配置抄送人。
 * <ul>
 *   <li>开始事件抄送 —— 流程启动成功后立刻触发</li>
 *   <li>结束事件抄送 —— 流程办结（status=3）时触发</li>
 * </ul>
 *
 * <p>20261014-A0-2 第 6 批：StartEventCcMapper/EndEventCcMapper 直连收敛为
 * {@link StartEventCcRepository} / {@link EndEventCcRepository} 两个新建领域端口。
 *
 * @author 陈伟华 Team
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EventCcApplicationService {

    private final StartEventCcRepository startEventCcRepository;
    private final EndEventCcRepository endEventCcRepository;
    // 复用 addCc：内部已自带 NotificationApplicationService.sendCarbonCopyNotification 三渠道推送
    private final InstCcApplicationService instCcApplicationService;

    /**
     * 触发开始事件抄送。流程启动成功后调用。
     * 独立事务，避免抄送通知随外层事务回滚。
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public int triggerStartEventCc(String instId, String procId, String starter) {
        if (instId == null || procId == null) {
            return 0;
        }
        List<StartEventCc> ccList;
        try {
            ccList = startEventCcRepository.findByProcId(procId);
        } catch (Exception e) {
            log.warn("[开始事件抄送] 读取配置失败: procId={}, err={}", procId, e.getMessage());
            return 0;
        }
        if (ccList == null || ccList.isEmpty()) {
            log.debug("[开始事件抄送] 无配置: procId={}", procId);
            return 0;
        }

        return dispatchCc(instId, procId, "开始事件",
                ccList.stream().map(StartEventCc::getOpinion).collect(Collectors.toList()),
                ccList.stream().map(StartEventCc::getCcUserId).collect(Collectors.toList()),
                starter);
    }

    /**
     * 触发结束事件抄送。流程办结（status=3）时调用。
     * 20261121-P0-1：REQUIRES_NEW → REQUIRED。本方法在办结外层事务内被同步调用，
     * 抄送记录必须与 status=3 原子提交/回滚；独立事务会在外层回滚时留下
     * 「流程未办结但结束抄送已发」的脏数据。
     */
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public int triggerEndEventCc(String instId, String procId, String starter) {
        if (instId == null || procId == null) {
            return 0;
        }
        List<EndEventCc> ccList;
        try {
            ccList = endEventCcRepository.findByProcId(procId);
        } catch (Exception e) {
            log.warn("[结束事件抄送] 读取配置失败: procId={}, err={}", procId, e.getMessage());
            return 0;
        }
        if (ccList == null || ccList.isEmpty()) {
            log.debug("[结束事件抄送] 无配置: procId={}", procId);
            return 0;
        }

        return dispatchCc(instId, procId, "结束事件",
                ccList.stream().map(EndEventCc::getOpinion).collect(Collectors.toList()),
                ccList.stream().map(EndEventCc::getCcUserId).collect(Collectors.toList()),
                starter);
    }

    /**
     * 通用：批量抄送 + 发通知。
     * <ul>
     *   <li>复用 InstCcApplicationService.addCc 写 fe_wf_inst_cc（addCc 内部已查 instInfo 拿 processName）</li>
     *   <li>复用 NotificationApplicationService.sendCarbonCopyNotification 发三渠道通知</li>
     * </ul>
     */
    private int dispatchCc(String instId, String procId, String scene, List<String> opinions, List<String> ccUserIds,
                           String starter) {
        if (ccUserIds == null || ccUserIds.isEmpty()) {
            return 0;
        }

        String stepName = scene;  // 开始事件 / 结束事件 作为节点名展示

        int success = 0;
        for (int i = 0; i < ccUserIds.size(); i++) {
            String ccUserId = ccUserIds.get(i);
            String opinion = (opinions != null && i < opinions.size()) ? opinions.get(i) : null;
            if (ccUserId == null || ccUserId.isBlank()) {
                continue;
            }
            try {
                // 写 fe_wf_inst_cc（addCc 内部已自带 NotificationApplicationService.sendCarbonCopyNotification）
                // CcSaveRequest 构造：instanceId, userId(发起人), stepId, stepName, taskId, opinion, ccUserIds
                CcSaveRequest req = new CcSaveRequest(
                        instId, starter, scene, stepName, scene + "_" + instId, opinion, java.util.List.of(ccUserId));
                var resp = instCcApplicationService.addCc(instId, req);
                if (resp != null && resp.success()) {
                    success++;
                }
            } catch (Exception e) {
                log.warn("[{}抄送] 失败: instId={}, ccUserId={}, err={}", scene, instId, ccUserId, e.getMessage());
            }
        }
        log.info("[{}抄送] 完成: instId={}, procId={}, 成功 {} 人", scene, instId, procId, success);
        return success;
    }
}