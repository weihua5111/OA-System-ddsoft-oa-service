package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.annotation.CQRSQueryService;
import org.flowengine.workflow.domain.model.instance.InstInfoQueryCriteria;
import org.flowengine.workflow.domain.model.instance.InstStep;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

/**
 * 流程监控数据服务
 * 职责：流程监控相关的统计和趋势分析
 * 开发时间：2026-09-05
 * 作者：chenweihua
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@CQRSQueryService(reason = "包含跨表统计查询，用于流程监控数据分析，不适合简单的Repository端口抽象")
public class ProcessMonitorDataService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessMonitorDataService.class);

    private final InstInfoRepository instInfoRepository;
    private final InstStepQueryRepository instStepQueryRepository;

    /**
     * 获取时间线
     */
    public List<Map<String, Object>> getTimeline(String instId) {
        log.info("获取时间线: instId={}", instId);

        if (instId == null || instId.isBlank()) {
            return Collections.emptyList();
        }

        List<InstStep> steps = instStepQueryRepository.findTimelineByInstId(instId);
        List<Map<String, Object>> timeline = new ArrayList<>();

        for (InstStep step : steps) {
            Map<String, Object> node = new HashMap<>();
            node.put("instId", step.getInstId());
            node.put("stepId", step.getStepId());
            node.put("stepName", step.getStepName());
            node.put("receiveTime", step.getReceiveTime());
            node.put("dealTime", step.getDealTime());
            node.put("dealUser", step.getDealUser());

            // 迁移兼容：旧端时间线依赖状态字段区分"待处理/已处理"，这里按 dealTime 是否为空统一收口。
            node.put("status", step.getDealTime() == null ? "PENDING" : "DONE");
            timeline.add(node);
        }

        return timeline;
    }

    /**
     * 统计自己实例百分比
     */
    public Map<String, Object> countOneselfInstPercentage(String userId) {
        log.info("统计自己实例百分比: userId={}", userId);

        Map<String, Object> result = new HashMap<>();
        
        try {
            InstInfoQueryCriteria totalCriteria = new InstInfoQueryCriteria();
            totalCriteria.setDeleteStatus(0);
            long totalInst = instInfoRepository.countByCriteria(totalCriteria);

            InstInfoQueryCriteria oneselfCriteria = new InstInfoQueryCriteria();
            oneselfCriteria.setDeleteStatus(0);
            oneselfCriteria.setStarter(userId);
            long oneselfInst = instInfoRepository.countByCriteria(oneselfCriteria);
            
            double percentage = totalInst > 0 ? (double) oneselfInst / totalInst * 100 : 0;
            
            result.put("total", totalInst);
            result.put("oneself", oneselfInst);
            result.put("percentage", percentage);
            
            log.info("统计自己实例百分比完成: total={}, oneself={}, percentage={}", totalInst, oneselfInst, percentage);
        } catch (Exception e) {
            log.error("统计自己实例百分比异常", e);
            result.put("total", 0);
            result.put("oneself", 0);
            result.put("percentage", 0);
        }
        
        return result;
    }

    /**
     * 统计申请办理数量
     */
    public Map<String, Object> countApplicationDoInstNum(String userId) {
        log.info("统计申请办理数量: userId={}", userId);

        Map<String, Object> result = new HashMap<>();
        
        try {
            InstInfoQueryCriteria applicationCriteria = new InstInfoQueryCriteria();
            applicationCriteria.setDeleteStatus(0);
            applicationCriteria.setStarter(userId);
            long applicationNum = instInfoRepository.countByCriteria(applicationCriteria);

            long doNum = instStepQueryRepository.countTodoByDealUser(userId);
            
            result.put("applicationNum", applicationNum);
            result.put("doNum", doNum);
            
            log.info("统计申请办理数量完成: applicationNum={}, doNum={}", applicationNum, doNum);
        } catch (Exception e) {
            log.error("统计申请办理数量异常", e);
            result.put("applicationNum", 0);
            result.put("doNum", 0);
        }
        
        return result;
    }

    /**
     * 获取实例列表统计
     */
    public Map<String, Object> getInstListCounts(Map<String, Object> data, String userId) {
        log.info("获取实例列表统计: userId={}, data={}", userId, data);

        Map<String, Object> counts = new HashMap<>();

        try {
            String procId = data != null ? (String) data.get("procId") : null;
            // 20261018-QA(11)：原 Integer status = (Integer) data.get("status") 声明后未使用，删除死局部变量

            // 总数
            InstInfoQueryCriteria totalCriteria = new InstInfoQueryCriteria();
            totalCriteria.setDeleteStatus(0);
            if (userId != null && !userId.isBlank()) {
                totalCriteria.setStarter(userId);
            }
            if (procId != null && !procId.isBlank()) {
                totalCriteria.setProcId(procId);
            }
            long total = instInfoRepository.countByCriteria(totalCriteria);

            // 待处理数量
            InstInfoQueryCriteria pendingCriteria = new InstInfoQueryCriteria();
            pendingCriteria.setDeleteStatus(0);
            pendingCriteria.setStatuses(List.of(1, 2));
            if (userId != null && !userId.isBlank()) {
                pendingCriteria.setStarter(userId);
            }
            if (procId != null && !procId.isBlank()) {
                pendingCriteria.setProcId(procId);
            }
            long pending = instInfoRepository.countByCriteria(pendingCriteria);

            // 已完成数量
            InstInfoQueryCriteria completedCriteria = new InstInfoQueryCriteria();
            completedCriteria.setDeleteStatus(0);
            completedCriteria.setStatus(3);
            if (userId != null && !userId.isBlank()) {
                completedCriteria.setStarter(userId);
            }
            if (procId != null && !procId.isBlank()) {
                completedCriteria.setProcId(procId);
            }
            long completed = instInfoRepository.countByCriteria(completedCriteria);

            counts.put("total", total);
            counts.put("pending", pending);
            counts.put("completed", completed);

            log.info("获取实例列表统计完成: total={}, pending={}, completed={}", total, pending, completed);
        } catch (Exception e) {
            log.error("获取实例列表统计异常", e);
            counts.put("total", 0);
            counts.put("pending", 0);
            counts.put("completed", 0);
        }

        return counts;
    }
}