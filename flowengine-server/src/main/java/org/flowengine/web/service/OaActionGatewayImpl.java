package org.flowengine.web.service;

import cn.dev33.satoken.stp.StpUtil;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.flowengine.application.form.service.FormDesignApplicationService;
import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.service.ImMessageApplicationService;
import org.flowengine.asset.application.service.AssetCommandAppService;
import org.flowengine.asset.application.service.PurchaseAppService;
import org.flowengine.asset.domain.model.entity.AssetInfo;
import org.flowengine.asset.domain.model.entity.AssetPurchaseOrder;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.community.application.community.service.CommunityService;
import org.flowengine.community.application.oa.service.OaCalendarEventApplicationService;
import org.flowengine.community.domain.model.oa.calendar.CalendarEvent;
import org.flowengine.crm.application.service.CustomerApplicationService;
import org.flowengine.crm.application.service.FollowupApplicationService;
import org.flowengine.crm.application.service.OpportunityApplicationService;
import org.flowengine.crm.domain.entity.FeCrmCustomer;
import org.flowengine.crm.domain.entity.FeCrmFollowup;
import org.flowengine.crm.domain.entity.FeCrmOpportunity;
import org.flowengine.form.application.formdata.FormDataSaveService;
import org.flowengine.application.form.service.FormTableDocApplicationService;
import org.flowengine.filemanager.application.filemanager.service.FeFileOperationService;
import org.flowengine.hr.application.attendance.cmd.HrAttRequestCmd;
import org.flowengine.hr.application.attendance.service.AttRequestEffectService;
import org.flowengine.hr.application.attendance.service.HrAttRequestApplicationService;
import org.flowengine.hr.domain.attendance.entity.HrAttRequest;
import org.flowengine.meeting.application.service.MeetingAppService;
import org.flowengine.meeting.domain.model.meeting.entity.Meeting;
import org.flowengine.meeting.domain.model.meeting.entity.Participant;
import org.flowengine.notice.application.SysNoticeApplicationService;
import org.flowengine.notice.domain.model.entity.FlowEngineSysNotice;
import org.flowengine.oaproject.task.application.service.CollabTaskActionService;
import org.flowengine.oaproject.task.application.service.OaTaskCheckItemService;
import org.flowengine.oaproject.task.application.service.OaTaskCommentService;
import org.flowengine.oaproject.task.application.service.OaTaskService;
import org.flowengine.okr.application.service.CheckinApplicationService;
import org.flowengine.okr.application.service.KeyResultApplicationService;
import org.flowengine.okr.application.service.ObjectiveApplicationService;
import org.flowengine.okr.application.service.PlanApplicationService;
import org.flowengine.okr.domain.gateway.OkrTaskCreateCmd;
import org.flowengine.pm.application.PmIssueApplicationService;
import org.flowengine.pm.application.PmMemberApplicationService;
import org.flowengine.pm.application.PmProjectApplicationService;
import org.flowengine.pm.domain.model.entity.PmIssue;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.studio.application.StudioPageApplicationService;
import org.flowengine.studio.application.StudioProjectApplicationService;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioProject;
import org.flowengine.system.service.ActionExecutorPort;
import org.flowengine.system.service.ActionGatewayActionPort;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.springframework.beans.factory.ObjectProvider;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceCreateDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceVO;
import org.flowengine.workflow.application.workflow.dto.TaskActionDTO;
import org.flowengine.workflow.application.workflow.service.ProcessInstanceApplicationService;
import org.flowengine.workflow.application.workflow.service.TaskApplicationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** OA 写操作网关实现（20261227-chenweihua）：复用流程/表单/IM/考勤领域应用服务，禁止直写业务表。
 *  D1-03-01：实现 ActionExecutorPort 将 Manifest 闸门的调用分派到确定性领域服务，
 *  并通过 invokeAction 提供统一入口（原有方法保持兼容）。 */
@Component
public class OaActionGatewayImpl implements OaActionGateway, ActionExecutorPort {

    @Autowired(required = false)
    private ActionGatewayActionPort actionGatewayPort;

    private final ProcessInstanceApplicationService processInstanceService;
    private final TaskApplicationService taskService;
    private final FormDataSaveService formDataSaveService;
    private final ImMessageApplicationService imMessageService;
    private final HrAttRequestApplicationService attRequestService;
    private final AttRequestEffectService attRequestEffectService;
    private final ObjectProvider<CollabTaskActionService> collabTaskActionProvider;
    private final FeFileOperationService fileOperationService;
    private final FormDesignApplicationService formDesignService;
    private final FormTableDocApplicationService formTableDocService;
    private final PmProjectApplicationService pmProjectService;
    private final PmMemberApplicationService pmMemberService;
    private final PmIssueApplicationService pmIssueService;
    private final OaTaskService oaTaskService;
    private final OaTaskCommentService oaTaskCommentService;
    private final OaTaskCheckItemService oaTaskCheckItemService;
    private final ObjectiveApplicationService objectiveService;
    private final KeyResultApplicationService keyResultService;
    private final CheckinApplicationService checkinService;
    private final PlanApplicationService planService;
    private final CustomerApplicationService customerService;
    private final OpportunityApplicationService opportunityService;
    private final FollowupApplicationService followupService;
    private final MeetingAppService meetingService;
    private final OaCalendarEventApplicationService calendarEventService;
    private final AssetCommandAppService assetCommandService;
    private final PurchaseAppService purchaseService;
    private final StudioProjectApplicationService studioProjectService;
    private final StudioPageApplicationService studioPageService;
    private final CommunityService communityService;
    private final SysNoticeApplicationService sysNoticeService;

    public OaActionGatewayImpl(ProcessInstanceApplicationService processInstanceService,
                               TaskApplicationService taskService,
                               FormDataSaveService formDataSaveService,
                               ImMessageApplicationService imMessageService,
                               HrAttRequestApplicationService attRequestService,
                               AttRequestEffectService attRequestEffectService,
                               ObjectProvider<CollabTaskActionService> collabTaskActionProvider,
                               FeFileOperationService fileOperationService,
                               FormDesignApplicationService formDesignService,
                               FormTableDocApplicationService formTableDocService,
                               PmProjectApplicationService pmProjectService,
                               PmMemberApplicationService pmMemberService,
                               PmIssueApplicationService pmIssueService,
                               OaTaskService oaTaskService,
                               OaTaskCommentService oaTaskCommentService,
                               OaTaskCheckItemService oaTaskCheckItemService,
                               ObjectiveApplicationService objectiveService,
                               KeyResultApplicationService keyResultService,
                               CheckinApplicationService checkinService,
                               PlanApplicationService planService,
                               CustomerApplicationService customerService,
                               OpportunityApplicationService opportunityService,
                               FollowupApplicationService followupService,
                               MeetingAppService meetingService,
                               OaCalendarEventApplicationService calendarEventService,
                               AssetCommandAppService assetCommandService,
                               PurchaseAppService purchaseService,
                               StudioProjectApplicationService studioProjectService,
                               StudioPageApplicationService studioPageService,
                               CommunityService communityService,
                               SysNoticeApplicationService sysNoticeService) {
        this.processInstanceService = processInstanceService;
        this.taskService = taskService;
        this.formDataSaveService = formDataSaveService;
        this.imMessageService = imMessageService;
        this.attRequestService = attRequestService;
        this.attRequestEffectService = attRequestEffectService;
        this.collabTaskActionProvider = collabTaskActionProvider;
        this.fileOperationService = fileOperationService;
        this.formDesignService = formDesignService;
        this.formTableDocService = formTableDocService;
        this.pmProjectService = pmProjectService;
        this.pmMemberService = pmMemberService;
        this.pmIssueService = pmIssueService;
        this.oaTaskService = oaTaskService;
        this.oaTaskCommentService = oaTaskCommentService;
        this.oaTaskCheckItemService = oaTaskCheckItemService;
        this.objectiveService = objectiveService;
        this.keyResultService = keyResultService;
        this.checkinService = checkinService;
        this.planService = planService;
        this.customerService = customerService;
        this.opportunityService = opportunityService;
        this.followupService = followupService;
        this.meetingService = meetingService;
        this.calendarEventService = calendarEventService;
        this.assetCommandService = assetCommandService;
        this.purchaseService = purchaseService;
        this.studioProjectService = studioProjectService;
        this.studioPageService = studioPageService;
        this.communityService = communityService;
        this.sysNoticeService = sysNoticeService;
    }

    @Override
    public Map<String, Object> startWorkflow(Long userId, String procId, String procKey, String title,
                                             String businessType, Map<String, Object> variables) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        ProcessInstanceCreateDTO dto = new ProcessInstanceCreateDTO();
        dto.setProcId(blankToNull(procId));
        dto.setProcKey(blankToNull(procKey));
        dto.setTitle(title);
        dto.setBusinessType(blankToNull(businessType));
        dto.setVariables(variables);
        ProcessInstanceVO vo = processInstanceService.start(dto, uid);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("instId", vo.getInstId());
        out.put("sn", vo.getSn());
        out.put("status", vo.getStatus());
        return out;
    }

    @Override
    public Map<String, Object> approveTask(Long userId, String taskId, String opinion, Map<String, Object> variables) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        TaskActionDTO dto = actionDto(taskId, uid, opinion);
        dto.setActionType("next");
        dto.setVariables(variables);
        String message = taskService.completeTask(taskId, dto);
        return result(message == null ? "" : message);
    }

    @Override
    public Map<String, Object> rejectTask(Long userId, String taskId, String opinion) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        TaskActionDTO dto = actionDto(taskId, uid, opinion);
        dto.setActionType("reject");
        dto.setRejectMode("source");
        String message = taskService.completeTask(taskId, dto);
        return result(message == null ? "" : message);
    }

    @Override
    public Map<String, Object> withdrawProcess(Long userId, String instId, String opinion) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        taskService.withdrawProcess(instId, uid, opinion == null ? "" : opinion);
        return result("流程已撤回");
    }

    @Override
    public Map<String, Object> transferTask(Long userId, String taskId, String targetUserId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        taskService.transferTask(taskId, targetUserId, uid);
        return result("任务已转办");
    }

    @Override
    public Map<String, Object> saveFormData(String tenantId, Long userId, String formKey, int version,
                                            Map<String, Object> formData, boolean draft, String bizKey) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            FormDataSaveService.SaveResult saved = formDataSaveService.saveStandalone(
                    formKey, version, formData, draft, uid, blankToNull(bizKey));
            if (!saved.success) {
                throw new IllegalStateException(saved.error == null ? "表单数据保存失败" : saved.error);
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("success", true);
            out.put("formKey", saved.formKey);
            out.put("formVersion", saved.formVersion);
            out.put("bizKey", saved.bizKey);
            out.put("tableName", saved.tableName);
            out.put("draft", draft);
            return out;
        });
    }

    @Override
    public Map<String, Object> sendImMessage(String tenantId, Long userId, String fromUsername, String toUserId,
                                             String content) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            MessageDTO msg = imMessageService.sendServerFriendMessage(uid, fromUsername, toUserId, content);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("success", true);
            out.put("msgId", msg.getMsgId());
            out.put("fromUserId", uid);
            out.put("toUserId", toUserId);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> submitLeave(String tenantId, Long userId, Long leaveTypeId, String startTime,
                                           String endTime, String reason, Long agentId, String remark) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            HrAttRequestCmd cmd = new HrAttRequestCmd();
            cmd.setKind("leave");
            cmd.setUserId(userId);
            cmd.setLeaveTypeId(leaveTypeId);
            cmd.setStartTime(startTime);
            cmd.setEndTime(endTime);
            cmd.setReason(reason);
            cmd.setAgentId(agentId);
            cmd.setRemark(remark);
            Long requestId = attRequestService.create(cmd);
            attRequestEffectService.submit(requestId);
            HrAttRequest saved = attRequestService.detail(requestId);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("success", true);
            out.put("requestId", String.valueOf(requestId));
            out.put("hours", saved == null ? null : saved.getHours());
            out.put("approvalStatus", saved == null ? "pending" : saved.getApprovalStatus());
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createCollabTask(String tenantId, Long userId, String userName, String title,
                                                String description, Integer priority, Long ownerId,
                                                String dueDate, Long projectId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> collabTaskAction().create(tenantId, userId, blankToDefault(userName, uid),
                title, description, priority, ownerId, parseDateTime(dueDate), projectId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> assignCollabTask(String tenantId, Long userId, String userName, Long taskId,
                                                Long executorId, String executorName) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> collabTaskAction().assign(tenantId, userId, blankToDefault(userName, uid),
                taskId, executorId, executorName));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> completeCollabTask(String tenantId, Long userId, String userName, Long taskId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> collabTaskAction().complete(tenantId, userId, blankToDefault(userName, uid), taskId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateTaskStatus(String tenantId, Long userId, String userName, Long taskId,
                                                Integer status, String reason) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> collabTaskAction().updateStatus(tenantId, userId,
                blankToDefault(userName, uid), taskId, status, reason));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createFileFolder(String tenantId, Long userId, String userName,
                                                String folderName, Long parentId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            Long id = fileOperationService.createFolder(folderName, parentId, uid, blankToDefault(userName, uid));
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("success", true);
            out.put("fileId", String.valueOf(id));
            out.put("fileName", folderName);
            out.put("folder", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> moveFile(String tenantId, Long userId, Long fileId, Long targetParentId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            boolean moved = fileOperationService.moveFile(fileId, targetParentId, uid);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("success", moved);
            out.put("fileId", String.valueOf(fileId));
            out.put("parentId", targetParentId == null ? null : String.valueOf(targetParentId));
            out.put("moved", moved);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> renameFile(String tenantId, Long userId, Long fileId, String newName) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            boolean renamed = fileOperationService.renameFile(fileId, newName, uid);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("success", renamed);
            out.put("fileId", String.valueOf(fileId));
            out.put("fileName", newName);
            out.put("updated", renamed);
            return out;
        });
    }

    // ==================== 批次 2：38 个写能力的领域网关入口（ADR-002 G3） ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateAssetInfo(String tenantId, Long userId, Long id, String status,
                                               String useStatus, String locationPath, String remark) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            AssetInfo saved = assetCommandService.updateOwnedInfo(tenantId, userId, id,
                    status, useStatus, locationPath, remark);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("assetId", String.valueOf(saved.getId()));
            out.put("updated", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createAssetPurchaseOrder(String tenantId, Long userId, Long supplierId,
                                                        String contractNo, BigDecimal totalAmount,
                                                        String orderDate, String expectedDate, String remark) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            AssetPurchaseOrder saved = purchaseService.createDraft(tenantId, userId, supplierId, contractNo,
                    totalAmount, parseDate(orderDate, "orderDate"), parseDate(expectedDate, "expectedDate"), remark);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("orderId", String.valueOf(saved.getId()));
            out.put("orderNo", saved.getOrderNo());
            out.put("totalAmount", saved.getTotalAmount());
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createCalendarEvent(String tenantId, Long userId, String title,
                                                   String startTime, String endTime, String content,
                                                   String location, Boolean allDay) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            CalendarEvent saved = calendarEventService.createPersonalEvent(tenantId, userId, title,
                    parseDateTime(startTime, "startTime"), parseDateTime(endTime, "endTime"),
                    content, location, Boolean.TRUE.equals(allDay));
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("eventId", String.valueOf(saved.getId()));
            out.put("title", saved.getTitle());
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createCrmCustomer(String tenantId, Long userId, String customerName,
                                                 String customerType, String industry, String contactPhone,
                                                 String remark) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            FeCrmCustomer saved = customerService.createByCapability(tenantId, customerName, customerType,
                    industry, remark, contactPhone);
            if (saved == null) {
                throw new IllegalStateException("客户创建失败");
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("customerId", String.valueOf(saved.getId()));
            out.put("customerNo", saved.getCustomerNo());
            out.put("customerName", saved.getCustomerName());
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createCrmFollowup(String tenantId, Long userId, String bizType, Long bizId,
                                                 String followType, String content, String nextContent,
                                                 String nextTime) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            FeCrmFollowup saved = followupService.createByCapability(tenantId, bizType, bizId, followType,
                    content, nextContent, parseDateTime(nextTime, "nextTime"));
            if (saved == null) {
                throw new IllegalStateException("跟进记录创建失败");
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("followupId", String.valueOf(saved.getId()));
            out.put("bizType", saved.getBizType());
            out.put("bizId", String.valueOf(saved.getBizId()));
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createCrmOpportunity(String tenantId, Long userId, String oppName,
                                                    Long customerId, BigDecimal amount, String stage,
                                                    String remark) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            FeCrmOpportunity saved = opportunityService.createByCapability(tenantId, oppName, customerId,
                    amount, stage, remark);
            if (saved == null) {
                throw new IllegalStateException("商机创建失败");
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("opportunityId", String.valueOf(saved.getId()));
            out.put("oppNo", saved.getOppNo());
            out.put("oppName", saved.getOppName());
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteFile(String tenantId, Long userId, Long fileId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            boolean deleted = fileOperationService.deleteOwnFile(tenantId, fileId, uid);
            if (!deleted) {
                throw new IllegalArgumentException("文件不存在或仅创建人可删除：" + fileId);
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("fileId", String.valueOf(fileId));
            out.put("deleted", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createFormDesign(String tenantId, Long userId, String formName,
                                                String groupName, String description, String content) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> formDesignService.createDesign(tenantId, uid, formName,
                groupName, description, content));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateFormDesign(String tenantId, Long userId, Long formId, String formName,
                                                String description, String content) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> formDesignService.updateDesign(tenantId, uid, formId,
                formName, description, content));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> publishFormDesign(String tenantId, Long userId, Long formId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> formDesignService.publishDesign(tenantId, uid, formId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteFormDesign(String tenantId, Long userId, Long formId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> formDesignService.deleteDesign(tenantId, uid, formId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createFormFieldVersion(String tenantId, Long userId, String userName,
                                                      boolean admin, String formId, String fieldProp,
                                                      String versionName, String fieldContent) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> formDesignService.createFieldVersion(tenantId, uid,
                blankToDefault(userName, uid), admin, formId, fieldProp, versionName, fieldContent));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createFormTableDoc(String tenantId, Long userId, String docName,
                                                  String docType, String content) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> formTableDocService.create(tenantId, uid, docName, docType, content));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createInfoArticle(String tenantId, Long userId, String userName,
                                                 String title, String content) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            Long articleId = communityService.createOwnedArticle(tenantId, uid, userName, title, content);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("articleId", String.valueOf(articleId));
            out.put("title", title);
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateInfoArticle(String tenantId, Long userId, Long articleId,
                                                 String title, String content) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            boolean updated = communityService.updateOwnedArticle(tenantId, uid, articleId, title, content);
            if (!updated) {
                throw new IllegalArgumentException("文章不存在或仅作者可编辑：" + articleId);
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("articleId", String.valueOf(articleId));
            out.put("updated", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createMeeting(String tenantId, Long userId, String userName, String title,
                                             String useDate, String startTime, String endTime,
                                             String content, String type) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            Meeting saved = meetingService.createByCapability(tenantId, title, parseDate(useDate, "useDate"),
                    parseTime(startTime, "startTime"), parseTime(endTime, "endTime"), content, type,
                    userId, blankToDefault(userName, uid));
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("meetingId", String.valueOf(saved.getId()));
            out.put("code", saved.getCode());
            out.put("title", saved.getTitle());
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> cancelMeeting(String tenantId, Long userId, String userName, Long meetingId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            Meeting saved = meetingService.cancelByHostOrCreator(tenantId, meetingId, userId,
                    blankToDefault(userName, uid));
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("meetingId", String.valueOf(meetingId));
            out.put("status", saved.getStatus());
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> replyMeeting(String tenantId, Long userId, Long meetingId, String reply) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            Participant saved = meetingService.replyByParticipant(tenantId, meetingId, userId, reply);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("meetingId", String.valueOf(meetingId));
            out.put("reply", saved.getReply());
            out.put("updated", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> sendNotice(String tenantId, Long userId, String toUserId, String content) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            FlowEngineSysNotice saved = sysNoticeService.sendDirectNotice(tenantId, userId, toUserId, content);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("noticeId", String.valueOf(saved.getId()));
            out.put("toUserId", saved.getToUserId());
            out.put("sent", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createOkrCheckin(String tenantId, Long userId, Long krId, BigDecimal currentValue,
                                                String confidence, String progressDesc, Long planId, Long taskId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        String confidenceCode = requireConfidenceCode(confidence);
        return inTenant(tenantId, () -> checkinService.createFromCapability(tenantId, userId, krId,
                currentValue, confidenceCode, progressDesc, planId, taskId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteOkrObjective(String tenantId, Long userId, Long objectiveId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> objectiveService.deleteFromCapability(tenantId, userId, objectiveId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createOkrKeyResult(String tenantId, Long userId, Long objectiveId, String title,
                                                  String description, String unit, BigDecimal startValue,
                                                  BigDecimal targetValue, BigDecimal currentValue) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> keyResultService.createFromCapability(tenantId, userId, objectiveId,
                title, description, unit, startValue, targetValue, currentValue));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateOkrKeyResult(String tenantId, Long userId, Long krId, String title,
                                                  BigDecimal currentValue, String status, String confidence) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        String confidenceCode = requireConfidenceCode(confidence);
        return inTenant(tenantId, () -> keyResultService.updateFromCapability(tenantId, userId, krId,
                title, currentValue, status, confidenceCode));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createOkrObjective(String tenantId, Long userId, Long deptId, Long cycleId,
                                                  String title, String description, BigDecimal weight) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> objectiveService.createFromCapability(tenantId, userId, deptId,
                cycleId, title, description, weight));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createOkrPlan(String tenantId, Long userId, Long objectiveId, Long krId,
                                             String title, String description, String startDate, String endDate,
                                             List<Map<String, Object>> tasks) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        List<OkrTaskCreateCmd> taskCmds = toOkrTaskCmds(tasks);
        return inTenant(tenantId, () -> planService.createFromCapability(tenantId, userId, objectiveId, krId,
                title, description, parseDate(startDate, "startDate"), parseDate(endDate, "endDate"), taskCmds));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateOkrObjective(String tenantId, Long userId, Long objectiveId, String title,
                                                  String description, String status, Integer progress) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> objectiveService.updateFromCapability(tenantId, userId, objectiveId,
                title, description, status, progress));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createProject(String tenantId, Long userId, String name, String description,
                                             String plannedStart, String plannedEnd, String visibility,
                                             Long typeId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            PmProject entity = new PmProject()
                    .setName(name)
                    .setDescription(description)
                    .setPlannedStart(parseDate(plannedStart, "plannedStart"))
                    .setPlannedEnd(parseDate(plannedEnd, "plannedEnd"))
                    .setVisibility(blankToNull(visibility))
                    .setTypeId(typeId);
            Long projectId = pmProjectService.create(entity);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("projectId", String.valueOf(projectId));
            out.put("code", entity.getProjectCode());
            out.put("name", entity.getName());
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateProject(String tenantId, Long userId, Long projectId, String name,
                                             String description, Integer version) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        if (version == null) {
            throw new IllegalArgumentException("更新项目必须提供乐观锁版本 version");
        }
        // 刻意不提供 status / progress 形参：
        // 项目状态由领域状态机承载（submitReview / review / start / cancel / archive，
        // 各自带 requireSubmittable / requireReviewable / requireStartable / requireCancellable / requireArchivable 门禁），
        // 通用 update 写 status 等于绕过状态机；progress 在领域侧没有任何写入口（仅创建时置 0），
        // 写进去只会得到一个没人维护的列。原先「收参数但不落库、仍返回 updated=true」是假成功，已改为签名层面不给这个口子。
        return inTenant(tenantId, () -> {
            PmProject entity = new PmProject()
                    .setId(projectId)
                    .setName(blankToNull(name))
                    .setDescription(blankToNull(description))
                    .setVersion(version);
            pmProjectService.update(entity);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("projectId", String.valueOf(projectId));
            out.put("updated", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createProjectIssue(String tenantId, Long userId, Long projectId, String title,
                                                  String description, String issueType, String priority,
                                                  String targetDate) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            PmIssue entity = new PmIssue()
                    .setProjectId(projectId)
                    .setTitle(title)
                    .setDescription(description)
                    .setIssueType(blankToNull(issueType))
                    .setPriority(blankToNull(priority))
                    .setTargetDate(parseDate(targetDate, "targetDate"));
            Long issueId = pmIssueService.insert(entity);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("issueId", String.valueOf(issueId));
            out.put("issueCode", entity.getIssueCode());
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> addProjectMember(String tenantId, Long userId, Long projectId,
                                                Long memberUserId, String roleCode) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        if (memberUserId == null) {
            throw new IllegalArgumentException("用户ID不能为空");
        }
        return inTenant(tenantId, () -> {
            String summary = pmMemberService.add(projectId, List.of(memberUserId),
                    blankToDefault(roleCode, "member"), 100);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("projectId", String.valueOf(projectId));
            out.put("userId", String.valueOf(memberUserId));
            out.put("added", addedFromSummary(summary));
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createStudioPage(String tenantId, Long userId, Long projectId, String pageName,
                                                Integer width, Integer height) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            StudioPage saved = studioPageService.createOwned(tenantId, userId, projectId, pageName, width, height);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("pageId", String.valueOf(saved.getId()));
            out.put("pageName", saved.getPageName());
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createStudioProject(String tenantId, Long userId, String projectName,
                                                   String projectType, String description) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            StudioProject saved = studioProjectService.createOwned(tenantId, userId, projectName,
                    projectType, description);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("projectId", String.valueOf(saved.getId()));
            out.put("projectName", saved.getProjectName());
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> addTaskCheckItem(String tenantId, Long userId, String userName, Long taskId,
                                                String title, Long subTaskId, String checkCycle, String dueDate) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> oaTaskCheckItemService.addCheckItemFromCapability(tenantId, userId,
                blankToDefault(userName, uid), taskId, title, subTaskId, checkCycle, dueDate));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> toggleTaskCheckItem(String tenantId, Long userId, String userName, Long itemId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> oaTaskCheckItemService.toggleCheckItemFromCapability(tenantId, userId,
                blankToDefault(userName, uid), itemId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> addTaskComment(String tenantId, Long userId, String userName, Long taskId,
                                              String content) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> oaTaskCommentService.addCommentFromCapability(tenantId, userId,
                blankToDefault(userName, uid), taskId, content));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteTask(String tenantId, Long userId, String userName, Long taskId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> oaTaskService.deleteTaskFromCapability(tenantId, userId,
                blankToDefault(userName, uid), taskId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> addTaskMember(String tenantId, Long userId, String userName, Long taskId,
                                             Long memberUserId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> oaTaskService.addTaskMemberFromCapability(tenantId, userId,
                blankToDefault(userName, uid), taskId, memberUserId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateTask(String tenantId, Long userId, String userName, Long taskId,
                                          String title, String description, Integer status, Integer priority,
                                          Integer progress, String dueDate) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> oaTaskService.updateTaskFromCapability(tenantId, userId,
                blankToDefault(userName, uid), taskId, title, description, status, priority, progress,
                parseDateTime(dueDate, "dueDate")));
    }

    private CollabTaskActionService collabTaskAction() {
        CollabTaskActionService service = collabTaskActionProvider.getIfAvailable();
        if (service == null) {
            throw new IllegalStateException("协作任务 Action Mesh 服务未装配");
        }
        return service;
    }

    private static LocalDateTime parseDateTime(String value) {
        return parseDateTime(value, "dueDate");
    }

    private static LocalDateTime parseDateTime(String value, String field) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String text = value.trim();
        try {
            return LocalDateTime.parse(text.replace(' ', 'T'));
        } catch (DateTimeParseException ignore) {
            // 继续尝试日期格式
        }
        try {
            return LocalDate.parse(text).atStartOfDay();
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(field + " 格式应为 yyyy-MM-dd 或 yyyy-MM-dd HH:mm");
        }
    }

    private static LocalDate parseDate(String value, String field) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(field + " 格式应为 yyyy-MM-dd");
        }
    }

    private static LocalTime parseTime(String value, String field) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalTime.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(field + " 格式应为 HH:mm");
        }
    }

    /**
     * OKR confidence 必须是领域枚举码：fe_okr_key_result.confidence 是 varchar(16) 枚举码列，
     * 传入 0-1 数值会污染数据（读侧对未知值兜底 ON_TRACK，脏值会被当成「正常」）。不发明数值→枚举阈值。
     */
    private static String requireConfidenceCode(String confidence) {
        if (confidence == null || confidence.isBlank()) {
            return null;
        }
        String code = confidence.trim();
        if (code.matches("-?\\d+(\\.\\d+)?")) {
            throw new IllegalArgumentException("confidence 必须是枚举码（on_track/at_risk/off_track）："
                    + "列是 varchar(16) 枚举码，写数值会污染数据，收到：" + code);
        }
        if (!"on_track".equals(code) && !"at_risk".equals(code) && !"off_track".equals(code)) {
            throw new IllegalArgumentException("confidence 仅支持枚举码 on_track/at_risk/off_track，收到：" + code);
        }
        return code;
    }

    private static List<OkrTaskCreateCmd> toOkrTaskCmds(List<Map<String, Object>> tasks) {
        if (tasks == null) {
            return null;
        }
        List<OkrTaskCreateCmd> cmds = new ArrayList<>();
        for (Map<String, Object> task : tasks) {
            if (task == null) {
                continue;
            }
            OkrTaskCreateCmd cmd = new OkrTaskCreateCmd();
            cmd.setTitle(str(task.get("title")));
            cmd.setDescription(str(task.get("description")));
            cmd.setOwnerId(longNum(task.get("ownerId")));
            cmd.setDeptId(longNum(task.get("deptId")));
            cmd.setPlanStart(parseDateTime(str(task.get("planStart")), "tasks.planStart"));
            cmd.setPlanEnd(parseDateTime(str(task.get("planEnd")), "tasks.planEnd"));
            cmd.setProjectId(longNum(task.get("projectId")));
            cmds.add(cmd);
        }
        return cmds;
    }

    private static boolean addedFromSummary(String summary) {
        if (summary == null) {
            return false;
        }
        String prefix = "成功加入 ";
        int start = summary.indexOf(prefix);
        int end = summary.indexOf(" 人", start + prefix.length());
        if (start < 0 || end < 0) {
            return false;
        }
        try {
            return Integer.parseInt(summary.substring(start + prefix.length(), end).trim()) > 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static String blankToDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    /** 显式绑定并校验能力上下文里的租户：缺失或与当前登录租户不一致一律拒绝并审计。 */
    private static <T> T inTenant(String tenantId, Supplier<T> action) {
        String tenant = TenantIsolationGuard.requireTenantForRequest(tenantId, "OaActionGateway");
        return TenantHelper.dynamic(tenant, action);
    }

    private static TaskActionDTO actionDto(String taskId, String uid, String opinion) {
        TaskActionDTO dto = new TaskActionDTO();
        dto.setTaskId(taskId);
        dto.setUserId(uid);
        dto.setOpinion(opinion == null ? "" : opinion);
        return dto;
    }

    private static Map<String, Object> result(String message) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        if (!message.isBlank()) {
            out.put("message", message);
        }
        return out;
    }

    private static String uid(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("缺少当前员工身份");
        }
        return String.valueOf(userId);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** D1-03-01 统一入口：委派 Action Gateway 完成 Manifest/Schema/风险/HITL/幂等/审计闸门。 */
    @Override
    public Map<String, Object> invokeAction(String tenantId, Long userId, String actionCode, String version,
                                            Map<String, Object> args, String requestKey, boolean agent,
                                            String confirmCode, Boolean dryRun) {
        if (actionGatewayPort == null) {
            throw new IllegalStateException("Action Gateway 未装配: " + actionCode);
        }
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return actionGatewayPort.invoke(actionCode, version, args, requestKey,
            tenantId == null ? null : tenantId + ":" + uid, agent, confirmCode, dryRun);
    }

    /** D1-03-01 执行器：仅分派到既有确定性领域服务方法，不直写业务表。 */
    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        Map<String, Object> a = args == null ? Map.of() : args;
        return switch (actionCode) {
            case "collab.task.create" -> createCollabTask(tenantId, userId, str(a.get("userName")),
                str(a.get("title")), str(a.get("description")), num(a.get("priority")),
                longNum(a.get("ownerId")), str(a.get("dueDate")), longNum(a.get("projectId")));
            case "collab.task.assign" -> assignCollabTask(tenantId, userId, str(a.get("userName")),
                longNum(a.get("taskId")), longNum(a.get("executorId")), str(a.get("executorName")));
            case "collab.task.complete" -> completeCollabTask(tenantId, userId,
                str(a.get("userName")), longNum(a.get("taskId")));
            case "form.design.publish" -> saveFormData(tenantId, userId, str(a.get("formKey")),
                a.get("version") == null ? 1 : num(a.get("version")), a,
                false, str(a.get("bizKey")));
            case "org.dept.query", "org.user.query", "org.role.query", "org.position.query",
                 "org.tree.query", "platform.tenant.query", "platform.quota.get" ->
                throw new IllegalStateException("[ACTION_READ_DIRECT] 只读 Action 由领域查询服务直供: " + actionCode);
            default -> throw new IllegalStateException("[ACTION_EXECUTOR_NOT_WIRED] 该 Action 尚未接入本执行器: " + actionCode);
        };
    }

    @Override
    public Map<String, Object> compensate(String compensationCode, Map<String, Object> args,
                                          String tenantId, Long userId) {
        // 补偿动作以确定性领域服务为准，记录补偿意图与操作者身份，禁止绕过审批状态机
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("compensation", compensationCode);
        out.put("invocationId", args == null ? null : args.get("invocationId"));
        out.put("operatorId", userId);
        out.put("tenantId", tenantId);
        return out;
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static Integer num(Object o) {
        if (o == null) return null;
        return o instanceof Number n ? n.intValue() : Integer.valueOf(String.valueOf(o));
    }

    private static Long longNum(Object o) {
        if (o == null) return null;
        return o instanceof Number n ? n.longValue() : Long.valueOf(String.valueOf(o));
    }

    /** 防止管理员代替他人执行写动作：HTTP 会话存在时，登录身份必须与待执行身份一致。 */
    private static void ensureLoginMatches(String uid) {
        try {
            Object loginId = StpUtil.getLoginIdDefaultNull();
            if (loginId != null && !uid.equals(String.valueOf(loginId))) {
                throw new IllegalStateException("OA 写操作必须以申请人本人身份确认执行");
            }
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception ignore) {
            // 无 Web 会话（定时任务等）时由各领域服务按传入身份兜底校验
        }
    }
}
