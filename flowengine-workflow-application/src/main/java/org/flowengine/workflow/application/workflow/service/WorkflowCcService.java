package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.WorkflowCc;
import org.flowengine.workflow.domain.repository.WorkflowCcRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 流程抄送服务
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class WorkflowCcService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(WorkflowCcService.class);

    private final WorkflowCcRepository workflowCcRepository;

    /**
     * 保存抄送信息
     */
    @Transactional(rollbackFor = Exception.class)
    public String saveCc(Map<String, Object> data) {
        String ccId = UUID.randomUUID().toString().replace("-", "");

        WorkflowCc cc = new WorkflowCc();
        cc.setCcId(ccId);
        cc.setInstId((String) data.get("instId"));
        cc.setStepInstId((String) data.get("stepInstId"));
        cc.setTaskId((String) data.get("taskId"));
        cc.setProcId((String) data.get("procId"));
        cc.setProcName((String) data.get("procName"));
        cc.setStepName((String) data.get("stepName"));
        cc.setStarterId((String) data.get("starterId"));
        cc.setStarterName((String) data.get("starterName"));
        cc.setStartTime(data.get("startTime") != null ?
                LocalDateTime.parse(data.get("startTime").toString()) : LocalDateTime.now());
        cc.setTitle((String) data.get("title"));
        cc.setUrgency((String) data.get("urgency"));
        cc.setCcUserId((String) data.get("ccUserId"));
        cc.setCcUserName((String) data.get("ccUserName"));
        cc.setCcTime(LocalDateTime.now());
        cc.setReadStatus(0);
        cc.setDelFlag(0);

        workflowCcRepository.save(cc);
        log.info("[抄送] 保存成功: ccId={}, instId={}, ccUserId={}", ccId, data.get("instId"), data.get("ccUserId"));
        return ccId;
    }

    /**
     * 根据抄送ID查询
     */
    public WorkflowCc getByCcId(String ccId) {
        return workflowCcRepository.findByCcId(ccId).orElse(null);
    }

    /**
     * 根据抄送人ID查询抄送列表
     */
    public List<WorkflowCc> getByCcUserId(String ccUserId) {
        return workflowCcRepository.findByCcUserId(ccUserId);
    }

    /**
     * 根据流程实例ID查询抄送列表
     */
    public List<WorkflowCc> getByInstId(String instId) {
        return workflowCcRepository.findByInstId(instId);
    }

    /**
     * 获取抄送人未读数量
     */
    public long getUnreadCount(String ccUserId) {
        return workflowCcRepository.countUnreadByCcUserId(ccUserId);
    }

    /**
     * 获取抄送人抄送总数
     */
    public long getTotalCount(String ccUserId) {
        return workflowCcRepository.countByCcUserId(ccUserId);
    }

    /**
     * 根据抄送ID更新阅读时间
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateReadTime(String ccId) {
        int rows = workflowCcRepository.updateReadTime(ccId, LocalDateTime.now());
        if (rows > 0) {
            log.info("[抄送] 更新阅读时间: ccId={}", ccId);
            return true;
        }
        return false;
    }

    /**
     * 根据实例ID和用户ID更新阅读时间
     * 将该用户在实例下的所有未读抄送标记为已读
     * 对应系统 updateInstInfoCcReadTime
     *
     * @param instId 流程实例ID
     * @param userId 用户ID
     * @return 更新数量
     */
    @Transactional(rollbackFor = Exception.class)
    public int updateReadTimeByInstAndUser(String instId, String userId) {
        int rows = workflowCcRepository.updateReadTimeByInstAndUser(instId, userId, LocalDateTime.now());
        log.info("[抄送] 按实例用户更新阅读时间: instId={}, userId={}, count={}", instId, userId, rows);
        return rows;
    }

    /**
     * 批量标记为已读
     */
    @Transactional(rollbackFor = Exception.class)
    public int markAllAsRead(String ccUserId) {
        int rows = workflowCcRepository.markAllAsRead(ccUserId, LocalDateTime.now());
        log.info("[抄送] 批量标记已读: ccUserId={}, count={}", ccUserId, rows);
        return rows;
    }

    /**
     * 测试抄送阅读时间- 返回阅读时长统计
     */
    public Map<String, Object> testCcReadTime(String ccUserId) {
        Map<String, Object> result = new HashMap<>();

        List<WorkflowCc> ccList = workflowCcRepository.findByCcUserId(ccUserId);
        if (ccList == null || ccList.isEmpty()) {
            result.put("total", 0);
            result.put("readCount", 0);
            result.put("unreadCount", 0);
            result.put("avgReadDuration", 0);
            result.put("readList", List.of());
            return result;
        }

        long readCount = ccList.stream().filter(cc -> cc.getReadStatus() != null && cc.getReadStatus() == 1).count();
        long unreadCount = ccList.size() - readCount;

        double avgReadDuration = 0;
        List<Map<String, Object>> readList = ccList.stream()
                .filter(cc -> cc.getReadStatus() != null && cc.getReadStatus() == 1
                        && cc.getCcTime() != null && cc.getReadTime() != null)
                .map(cc -> {
                    long minutes = Duration.between(cc.getCcTime(), cc.getReadTime()).toMinutes();
                    Map<String, Object> item = new HashMap<>();
                    item.put("ccId", cc.getCcId());
                    item.put("title", cc.getTitle());
                    item.put("ccTime", cc.getCcTime());
                    item.put("readTime", cc.getReadTime());
                    item.put("durationMinutes", minutes);
                    return item;
                })
                .toList();

        if (!readList.isEmpty()) {
            avgReadDuration = readList.stream()
                    .mapToLong(item -> (Long) item.get("durationMinutes"))
                    .average()
                    .orElse(0);
        }

        result.put("total", ccList.size());
        result.put("readCount", readCount);
        result.put("unreadCount", unreadCount);
        result.put("avgReadDuration", avgReadDuration);
        result.put("readList", readList);

        log.info("[抄送] 阅读时间统计: ccUserId={}, total={}, readCount={}, avgReadDuration={}min",
                ccUserId, ccList.size(), readCount, avgReadDuration);
        return result;
    }
}
