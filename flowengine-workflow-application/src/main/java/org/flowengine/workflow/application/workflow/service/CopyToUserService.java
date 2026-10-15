package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.constant.TenantConstants;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.workflow.application.component.CopyToUserComponent;
import org.flowengine.workflow.application.component.CopyToUserComponent.*;
import org.flowengine.workflow.domain.model.instance.WorkflowCc;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 抄送用户服务- 提供高级抄送业务逻辑
 *
 * 功能:
 * - 流程实例抄送
 * - 抄送查询与统计
 * - 阅读状态管理
 * - 抄送通知发送 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class CopyToUserService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CopyToUserService.class);

    private final CopyToUserComponent copyToUserComponent;

    /**
     * 失效策略（P2-1 整改）：单条读写按 ccId 精确失效；markAllAsRead 影响该用户全部抄送
     * 详情键（键集合未知），保留整命名空间失效。
     */
    private static final String CACHE_NAME = "workflow:copyto:service";

    /**
     * 执行流程抄送
     */
    @Transactional(rollbackFor = Exception.class)
    public String doCopyTo(CopyToRequest request) {
        log.info("[抄送服务] 执行抄送: instId={}, title={}, ccUserId={}",
                request.getInstId(), request.getTitle(), request.getCcUserId());

        CcRecordDTO dto = CcRecordDTO.builder()
                .instId(request.getInstId())
                .stepInstId(request.getStepInstId())
                .taskId(request.getTaskId())
                .procId(request.getProcId())
                .procName(request.getProcName())
                .stepName(request.getStepName())
                .starterId(request.getStarterId())
                .starterName(request.getStarterName())
                .startTime(request.getStartTime())
                .title(request.getTitle())
                .urgency(request.getUrgency())
                .ccUserId(request.getCcUserId())
                .ccUserName(request.getCcUserName())
                .tenantId(resolveTenantId())
                .build();

        return copyToUserComponent.createCcRecord(dto);
    }

    /**
     * 批量执行流程抄送
     */
    @Transactional(rollbackFor = Exception.class)
    public List<String> batchCopyTo(BatchCopyToRequest request) {
        log.info("[抄送服务] 批量执行抄送: instId={}, count={}",
                request.getInstId(), request.getCcUsers().size());

        BatchCcRecordDTO dto = BatchCcRecordDTO.builder()
                .instId(request.getInstId())
                .stepInstId(request.getStepInstId())
                .taskId(request.getTaskId())
                .procId(request.getProcId())
                .procName(request.getProcName())
                .stepName(request.getStepName())
                .starterId(request.getStarterId())
                .starterName(request.getStarterName())
                .startTime(request.getStartTime())
                .title(request.getTitle())
                .urgency(request.getUrgency())
                .ccUsers(request.getCcUsers())
                .tenantId(resolveTenantId())
                .build();

        return copyToUserComponent.batchCreateCcRecords(dto);
    }

    /**
     * 获取用户的抄送列表
     */
    public List<WorkflowCc> getUserCcList(String ccUserId, Integer readStatus) {
        if (readStatus != null) {
            CcFilterDTO filter = new CcFilterDTO();
            filter.setCcUserId(ccUserId);
            filter.setReadStatus(readStatus);
            return copyToUserComponent.getCcListWithFilter(filter);
        }
        return copyToUserComponent.getByCcUserId(ccUserId);
    }

    /**
     * 获取流程实例的抄送列表
     */
    public List<WorkflowCc> getInstCcList(String instId) {
        return copyToUserComponent.getByInstId(instId);
    }

    /**
     * 租户ID一律取服务端登录态，不接受客户端入参（P2-5）。
     * <p>
     * 原实现直接把 {@code request.getTenantId()} 写进抄送记录，租户归属完全由调用方说了算，
     * 等于开放了"把数据写到任意租户下"的越权写入面。本类当前零调用方（尚未接入，暂不可利用），
     * 但一旦接入就是现成的漏洞，这里先按服务端上下文收敛。
     */
    private Long resolveTenantId() {
        try {
            String tenantId = LoginHelper.getTenantId();
            if (tenantId != null && !tenantId.isBlank()) {
                return Long.valueOf(tenantId.trim());
            }
        } catch (Exception e) {
            log.warn("[抄送服务] 获取登录态租户ID失败，回退默认租户: err={}", e.getMessage());
        }
        return Long.valueOf(TenantConstants.DEFAULT_TENANT_ID);
    }

    /**
     * 标记抄送为已读
     */
    @CacheEvict(value = CACHE_NAME, key = "'detail_' + #ccId")
    public boolean markCcAsRead(String ccId) {
        return copyToUserComponent.markAsRead(ccId);
    }

    /**
     * 标记所有抄送为已读
     */
    // 批量写：该用户下所有抄送详情均已变更，键集合未知，保留整命名空间失效
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public int markAllAsRead(String ccUserId) {
        return copyToUserComponent.markAllAsRead(ccUserId);
    }

    /**
     * 获取未读抄送数量
     */
    public long getUnreadCount(String ccUserId) {
        return copyToUserComponent.getUnreadCount(ccUserId);
    }

    /**
     * 获取抄送统计
     */
    public CcStatistics getStatistics(String ccUserId) {
        return copyToUserComponent.getStatistics(ccUserId);
    }

    /**
     * 删除抄送记录
     */
    @CacheEvict(value = CACHE_NAME, key = "'detail_' + #ccId")
    public boolean deleteCc(String ccId) {
        return copyToUserComponent.deleteCcRecord(ccId);
    }

    /**
     * 获取抄送详情
     */
    @Cacheable(value = CACHE_NAME, key = "'detail_' + #ccId")
    public WorkflowCc getCcDetail(String ccId) {
        return copyToUserComponent.getByCcId(ccId);
    }

    // ==================== 请求DTO ====================

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class CopyToRequest {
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

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class BatchCopyToRequest {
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
}
