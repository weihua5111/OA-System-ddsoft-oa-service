package org.flowengine.workflow.application.component;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowCcMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowCcPO;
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

    private final WorkflowCcMapper workflowCcMapper;

    public String createCcRecord(CcRecordDTO dto) {
        WorkflowCcPO po = new WorkflowCcPO();
        po.setInstId(dto.getInstId());
        po.setStepInstId(dto.getStepInstId());
        po.setTaskId(dto.getTaskId());
        po.setProcId(dto.getProcId());
        po.setProcName(dto.getProcName());
        po.setStepName(dto.getStepName());
        po.setStarterId(dto.getStarterId());
        po.setStarterName(dto.getStarterName());
        po.setStartTime(dto.getStartTime());
        po.setTitle(dto.getTitle());
        po.setUrgency(dto.getUrgency());
        po.setCcUserId(dto.getCcUserId());
        po.setCcUserName(dto.getCcUserName());
        po.setTenantId(dto.getTenantId());
        po.setReadStatus(0);
        po.setDelFlag(0);
        po.setCreateTime(LocalDateTime.now());

        workflowCcMapper.insert(po);
        log.info("[抄送组件] 创建抄送记录成功: id={}", po.getId());

        return String.valueOf(po.getId());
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

    public List<WorkflowCcPO> getByCcUserId(String ccUserId) {
        return workflowCcMapper.selectByCcUserId(ccUserId);
    }

    public List<WorkflowCcPO> getByInstId(String instId) {
        return workflowCcMapper.selectByInstId(instId);
    }

    public List<WorkflowCcPO> getCcListWithFilter(CcFilterDTO filter) {
        return workflowCcMapper.selectByCcUserIdAndReadStatus(filter.getCcUserId(), filter.getReadStatus());
    }

    public boolean markAsRead(String ccId) {
        WorkflowCcPO po = workflowCcMapper.selectByCcId(ccId);
        if (po == null) {
            return false;
        }
        po.setReadStatus(1);
        po.setReadTime(LocalDateTime.now());
        workflowCcMapper.updateById(po);
        return true;
    }

    public int markAllAsRead(String ccUserId) {
        return workflowCcMapper.updateAllToReadByCcUserId(ccUserId, LocalDateTime.now());
    }

    public long getUnreadCount(String ccUserId) {
        return workflowCcMapper.countUnreadByCcUserId(ccUserId);
    }

    public CcStatistics getStatistics(String ccUserId) {
        CcStatistics stats = new CcStatistics();
        stats.setTotalCount(workflowCcMapper.countByCcUserId(ccUserId));
        stats.setUnreadCount(workflowCcMapper.countUnreadByCcUserId(ccUserId));
        stats.setReadCount(stats.getTotalCount() - stats.getUnreadCount());
        return stats;
    }

    public boolean deleteCcRecord(String ccId) {
        return workflowCcMapper.deleteByCcId(ccId) > 0;
    }

    public WorkflowCcPO getByCcId(String ccId) {
        return workflowCcMapper.selectByCcId(ccId);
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
