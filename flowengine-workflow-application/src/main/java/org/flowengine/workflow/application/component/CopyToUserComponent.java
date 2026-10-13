package org.flowengine.workflow.application.component;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.WorkflowCc;
import org.flowengine.workflow.domain.repository.WorkflowCcRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 抄送用户组件
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class CopyToUserComponent {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CopyToUserComponent.class);

    private final WorkflowCcRepository workflowCcRepository;

    public String createCcRecord(CcRecordDTO dto) {
        WorkflowCc cc = new WorkflowCc();
        cc.setInstId(dto.getInstId());
        cc.setStepInstId(dto.getStepInstId());
        cc.setTaskId(dto.getTaskId());
        cc.setProcId(dto.getProcId());
        cc.setProcName(dto.getProcName());
        cc.setStepName(dto.getStepName());
        cc.setStarterId(dto.getStarterId());
        cc.setStarterName(dto.getStarterName());
        cc.setStartTime(dto.getStartTime());
        cc.setTitle(dto.getTitle());
        cc.setUrgency(dto.getUrgency());
        cc.setCcUserId(dto.getCcUserId());
        cc.setCcUserName(dto.getCcUserName());
        cc.setTenantId(dto.getTenantId());
        cc.setReadStatus(0);
        cc.setDelFlag(0);
        cc.setCreateTime(LocalDateTime.now());

        WorkflowCc saved = workflowCcRepository.save(cc);
        log.info("[抄送组件] 创建抄送记录成功: id={}", saved.getId());

        return String.valueOf(saved.getId());
    }

    public List<String> batchCreateCcRecords(BatchCcRecordDTO dto) {
        List<String> ids = new ArrayList<>();

        if (dto.getCcUsers() != null) {
            for (CcUserDTO ccUser : dto.getCcUsers()) {
                CcRecordDTO recordDto = CcRecordDTO.builder()
                        .instId(dto.getInstId())
                        .stepInstId(dto.getStepInstId())
                        .taskId(dto.getTaskId())
                        .procId(dto.getProcId())
                        .procName(dto.getProcName())
                        .stepName(dto.getStepName())
                        .starterId(dto.getStarterId())
                        .starterName(dto.getStarterName())
                        .startTime(dto.getStartTime())
                        .title(dto.getTitle())
                        .urgency(dto.getUrgency())
                        .ccUserId(ccUser.getUserId())
                        .ccUserName(ccUser.getUserName())
                        .tenantId(dto.getTenantId())
                        .build();

                String id = createCcRecord(recordDto);
                ids.add(id);
            }
        }

        log.info("[抄送组件] 批量创建抄送记录成功: count={}", ids.size());
        return ids;
    }

    public List<WorkflowCc> getByCcUserId(String ccUserId) {
        return workflowCcRepository.findByCcUserId(ccUserId);
    }

    public List<WorkflowCc> getByInstId(String instId) {
        return workflowCcRepository.findByInstId(instId);
    }

    public List<WorkflowCc> getCcListWithFilter(CcFilterDTO filter) {
        return workflowCcRepository.findByCcUserIdAndReadStatus(filter.getCcUserId(), filter.getReadStatus());
    }

    public boolean markAsRead(String ccId) {
        // 20261013-A0-2 保持原「先查后写」语义：查不到直接返回 false，查到则整条写回。
        // 注意 save 走的是整条 updateById，不是只 update read_status/read_time 两列。
        WorkflowCc cc = workflowCcRepository.findByCcId(ccId).orElse(null);
        if (cc == null) {
            return false;
        }
        cc.setReadStatus(1);
        cc.setReadTime(LocalDateTime.now());
        workflowCcRepository.save(cc);
        return true;
    }

    public int markAllAsRead(String ccUserId) {
        return workflowCcRepository.markAllAsRead(ccUserId, LocalDateTime.now());
    }

    public long getUnreadCount(String ccUserId) {
        return workflowCcRepository.countUnreadByCcUserId(ccUserId);
    }

    public CcStatistics getStatistics(String ccUserId) {
        CcStatistics stats = new CcStatistics();
        stats.setTotalCount(workflowCcRepository.countByCcUserId(ccUserId));
        stats.setUnreadCount(workflowCcRepository.countUnreadByCcUserId(ccUserId));
        stats.setReadCount(stats.getTotalCount() - stats.getUnreadCount());
        return stats;
    }

    public boolean deleteCcRecord(String ccId) {
        return workflowCcRepository.deleteByCcId(ccId);
    }

    public WorkflowCc getByCcId(String ccId) {
        return workflowCcRepository.findByCcId(ccId).orElse(null);
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CcRecordDTO {
        private String instId;
        private String stepInstId;
        private String taskId;
        private String procId;
        private String procName;
        private String stepName;
        private String starterId;
        private String starterName;
        private LocalDateTime startTime;
        private String title;
        private String urgency;
        private String ccUserId;
        private String ccUserName;
        private Long tenantId;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BatchCcRecordDTO {
        private String instId;
        private String stepInstId;
        private String taskId;
        private String procId;
        private String procName;
        private String stepName;
        private String starterId;
        private String starterName;
        private LocalDateTime startTime;
        private String title;
        private String urgency;
        private List<CcUserDTO> ccUsers;
        private Long tenantId;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CcUserDTO {
        private String userId;
        private String userName;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CcFilterDTO {
        private String ccUserId;
        private Integer readStatus;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CcStatistics {
        private long totalCount;
        private long unreadCount;
        private long readCount;
    }
}
