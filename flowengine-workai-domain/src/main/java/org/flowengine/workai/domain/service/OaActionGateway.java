package org.flowengine.workai.domain.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * OA 写操作网关（20261227-chenweihua）：由业务模块（server）提供实现，复用流程领域应用服务，
 * 禁止在 workai 内直接拼接业务表完成流程动作。所有方法均以原始发起人/办理人身份执行。
 */
public interface OaActionGateway {

    Map<String, Object> startWorkflow(Long userId, String procId, String procKey, String title,
                                      String businessType, Map<String, Object> variables);

    Map<String, Object> approveTask(Long userId, String taskId, String opinion, Map<String, Object> variables);

    Map<String, Object> rejectTask(Long userId, String taskId, String opinion);

    Map<String, Object> withdrawProcess(Long userId, String instId, String opinion);

    Map<String, Object> transferTask(Long userId, String taskId, String targetUserId);

    /** 保存独立表单数据（复用 FormDataSaveService，不直写物理表）。 */
    Map<String, Object> saveFormData(String tenantId, Long userId, String formKey, int version,
                                     Map<String, Object> formData, boolean draft, String bizKey);

    /** 以员工本人身份发送 IM 好友文本消息（复用 ImMessageApplicationService）。 */
    Map<String, Object> sendImMessage(String tenantId, Long userId, String fromUsername, String toUserId,
                                      String content);

    /** 创建并提交请假申请（复用 HR 考勤单据与余额冻结服务）。 */
    Map<String, Object> submitLeave(String tenantId, Long userId, Long leaveTypeId, String startTime,
                                    String endTime, String reason, Long agentId, String remark);

    /** 创建协作任务（复用 OaTaskService，写任务/成员/日志/应读名单并落标准事件）。 */
    Map<String, Object> createCollabTask(String tenantId, Long userId, String userName, String title,
                                         String description, Integer priority, Long ownerId,
                                         String dueDate, Long projectId);

    /** 分派协作任务负责人（复用 OaTaskService，权限与通知保持一致）。 */
    Map<String, Object> assignCollabTask(String tenantId, Long userId, String userName, Long taskId,
                                         Long executorId, String executorName);

    /** 完成协作任务（复用 OaTaskService，保留协同者校验与完成通知）。 */
    Map<String, Object> completeCollabTask(String tenantId, Long userId, String userName, Long taskId);

    /**
     * 更新协作任务状态（复用 OaTaskService 9 态状态机）。
     * status 必须是领域编码：1 草稿 / 2 待开始 / 3 进行中 / 4 待提交 / 5 待验收 / 6 已完成 / 7 已暂停 / 8 已取消 / 9 已结束。
     */
    Map<String, Object> updateTaskStatus(String tenantId, Long userId, String userName, Long taskId,
                                         Integer status, String reason);

    /** 新建文件夹（复用 FeFileOperationService：推导层级/父路径并自动授权创建者）。 */
    Map<String, Object> createFileFolder(String tenantId, Long userId, String userName,
                                         String folderName, Long parentId);

    /** 移动文件（复用 FeFileOperationService：归属校验 + 防环校验 + FileMovedEvent）。 */
    Map<String, Object> moveFile(String tenantId, Long userId, Long fileId, Long targetParentId);

    /** 重命名文件（复用 FeFileOperationService：归属校验 + FileRenamedEvent）。 */
    Map<String, Object> renameFile(String tenantId, Long userId, Long fileId, String newName);

    // ==================== 批次 2：38 个写能力的领域网关入口（ADR-002 G3） ====================

    /** 更新资产信息（asset.info.update，复用 AssetCommandAppService#updateOwnedInfo）。 */
    Map<String, Object> updateAssetInfo(String tenantId, Long userId, Long id, String status,
                                        String useStatus, String locationPath, String remark);

    /** 新建资产采购单草稿（asset.purchase_order.create，复用 PurchaseAppService#createDraft）。 */
    Map<String, Object> createAssetPurchaseOrder(String tenantId, Long userId, Long supplierId,
                                                 String contractNo, BigDecimal totalAmount,
                                                 String orderDate, String expectedDate, String remark);

    /** 创建个人日程（calendar.event.create，复用 OaCalendarEventApplicationService#createPersonalEvent）。 */
    Map<String, Object> createCalendarEvent(String tenantId, Long userId, String title,
                                            String startTime, String endTime, String content,
                                            String location, Boolean allDay);

    /** 新建客户（crm.customer.create，复用 CustomerApplicationService#createByCapability）。 */
    Map<String, Object> createCrmCustomer(String tenantId, Long userId, String customerName,
                                          String customerType, String industry, String contactPhone,
                                          String remark);

    /** 新增跟进记录（crm.followup.create，复用 FollowupApplicationService#createByCapability）。 */
    Map<String, Object> createCrmFollowup(String tenantId, Long userId, String bizType, Long bizId,
                                          String followType, String content, String nextContent,
                                          String nextTime);

    /** 新建商机（crm.opportunity.create，复用 OpportunityApplicationService#createByCapability）。 */
    Map<String, Object> createCrmOpportunity(String tenantId, Long userId, String oppName,
                                             Long customerId, BigDecimal amount, String stage,
                                             String remark);

    /** 删除本人创建的文件至回收站（file.delete，复用 FeFileOperationService#deleteOwnFile）。 */
    Map<String, Object> deleteFile(String tenantId, Long userId, Long fileId);

    /** 新建表单设计（form.design.create，复用 FormDesignApplicationService#createDesign）。 */
    Map<String, Object> createFormDesign(String tenantId, Long userId, String formName,
                                         String groupName, String description, String content);

    /** 编辑表单设计（form.design.update，复用 FormDesignApplicationService#updateDesign）。 */
    Map<String, Object> updateFormDesign(String tenantId, Long userId, Long formId, String formName,
                                         String description, String content);

    /** 发布表单设计（form.design.publish，复用 FormDesignApplicationService#publishDesign）。 */
    Map<String, Object> publishFormDesign(String tenantId, Long userId, Long formId);

    /** 删除表单设计（form.design.delete，复用 FormDesignApplicationService#deleteDesign）。 */
    Map<String, Object> deleteFormDesign(String tenantId, Long userId, Long formId);

    /** 新增表单字段版本（form.field.version.create，复用 FormDesignApplicationService#createFieldVersion）。 */
    Map<String, Object> createFormFieldVersion(String tenantId, Long userId, String userName,
                                               boolean admin, String formId, String fieldProp,
                                               String versionName, String fieldContent);

    /** 新建表单数据表文档（form.table.create，复用 FormTableDocApplicationService#create）。 */
    Map<String, Object> createFormTableDoc(String tenantId, Long userId, String docName,
                                           String docType, String content);

    /** 发布信息文章（info.article.create，复用 CommunityService#createOwnedArticle）。 */
    Map<String, Object> createInfoArticle(String tenantId, Long userId, String userName,
                                          String title, String content);

    /** 编辑本人文章（info.article.update，复用 CommunityService#updateOwnedArticle）。 */
    Map<String, Object> updateInfoArticle(String tenantId, Long userId, Long articleId,
                                          String title, String content);

    /** 创建会议草稿（meeting.create，复用 MeetingAppService#createByCapability）。 */
    Map<String, Object> createMeeting(String tenantId, Long userId, String userName, String title,
                                      String useDate, String startTime, String endTime,
                                      String content, String type);

    /** 取消会议（meeting.cancel，复用 MeetingAppService#cancelByHostOrCreator）。 */
    Map<String, Object> cancelMeeting(String tenantId, Long userId, String userName, Long meetingId);

    /** 会议回执（meeting.participant.reply，复用 MeetingAppService#replyByParticipant，reply 上限 16）。 */
    Map<String, Object> replyMeeting(String tenantId, Long userId, Long meetingId, String reply);

    /** 发送站内通知（notice.send，复用 SysNoticeApplicationService#sendDirectNotice）。 */
    Map<String, Object> sendNotice(String tenantId, Long userId, String toUserId, String content);

    /**
     * 新增 OKR 进展（okr.checkin.create，复用 CheckinApplicationService#createFromCapability）。
     * confidence 必须是领域枚举码 on_track / at_risk / off_track，网关显式拒绝数值入参。
     */
    Map<String, Object> createOkrCheckin(String tenantId, Long userId, Long krId, BigDecimal currentValue,
                                         String confidence, String progressDesc, Long planId, Long taskId);

    /** 删除 OKR 目标（okr.delete，复用 ObjectiveApplicationService#deleteFromCapability）。 */
    Map<String, Object> deleteOkrObjective(String tenantId, Long userId, Long objectiveId);

    /** 新增关键结果（okr.kr.create，复用 KeyResultApplicationService#createFromCapability）。 */
    Map<String, Object> createOkrKeyResult(String tenantId, Long userId, Long objectiveId, String title,
                                           String description, String unit, BigDecimal startValue,
                                           BigDecimal targetValue, BigDecimal currentValue);

    /**
     * 更新关键结果（okr.kr.update，复用 KeyResultApplicationService#updateFromCapability）。
     * confidence 必须是领域枚举码 on_track / at_risk / off_track，网关显式拒绝数值入参。
     */
    Map<String, Object> updateOkrKeyResult(String tenantId, Long userId, Long krId, String title,
                                           BigDecimal currentValue, String status, String confidence);

    /** 新建 OKR 目标（okr.objective.create，复用 ObjectiveApplicationService#createFromCapability）。 */
    Map<String, Object> createOkrObjective(String tenantId, Long userId, Long deptId, Long cycleId,
                                           String title, String description, BigDecimal weight);

    /** 新增 OKR 行动计划（okr.plan.create，复用 PlanApplicationService#createFromCapability）。 */
    Map<String, Object> createOkrPlan(String tenantId, Long userId, Long objectiveId, Long krId,
                                      String title, String description, String startDate, String endDate,
                                      List<Map<String, Object>> tasks);

    /** 更新 OKR 目标（okr.update，复用 ObjectiveApplicationService#updateFromCapability）。 */
    Map<String, Object> updateOkrObjective(String tenantId, Long userId, Long objectiveId, String title,
                                           String description, String status, Integer progress);

    /** 新建项目（project.create，复用 PmProjectApplicationService#create，需显式 typeId）。 */
    Map<String, Object> createProject(String tenantId, Long userId, String name, String description,
                                      String plannedStart, String plannedEnd, String visibility, Long typeId);

    /**
     * 更新项目（project.update，复用 PmProjectApplicationService#update，需显式乐观锁 version）。
     *
     * <p>刻意不接受 status / progress：项目状态由领域状态机承载
     * （submitReview / review / start / cancel / archive），通用更新写状态等于绕过状态机；
     * progress 在领域侧没有写入口。要改状态应新增专用能力，而不是塞进通用更新。
     */
    Map<String, Object> updateProject(String tenantId, Long userId, Long projectId, String name,
                                      String description, Integer version);

    /** 新建项目问题（project.issue.create，复用 PmIssueApplicationService#insert，需显式 targetDate）。 */
    Map<String, Object> createProjectIssue(String tenantId, Long userId, Long projectId, String title,
                                           String description, String issueType, String priority,
                                           String targetDate);

    /** 添加项目成员（project.member.add，复用 PmMemberApplicationService#add）。 */
    Map<String, Object> addProjectMember(String tenantId, Long userId, Long projectId, Long memberUserId,
                                         String roleCode);

    /** 新建设计页面（studio.page.create，复用 StudioPageApplicationService#createOwned）。 */
    Map<String, Object> createStudioPage(String tenantId, Long userId, Long projectId, String pageName,
                                         Integer width, Integer height);

    /** 创建设计项目（studio.project.create，复用 StudioProjectApplicationService#createOwned）。 */
    Map<String, Object> createStudioProject(String tenantId, Long userId, String projectName,
                                            String projectType, String description);

    /** 新增任务检查项（task.checklist.add，复用 OaTaskCheckItemService#addCheckItemFromCapability，需显式 subTaskId）。 */
    Map<String, Object> addTaskCheckItem(String tenantId, Long userId, String userName, Long taskId,
                                         String title, Long subTaskId, String checkCycle, String dueDate);

    /** 切换任务检查项（task.checklist.toggle，复用 OaTaskCheckItemService#toggleCheckItemFromCapability）。 */
    Map<String, Object> toggleTaskCheckItem(String tenantId, Long userId, String userName, Long itemId);

    /** 添加任务评论（task.comment.add，复用 OaTaskCommentService#addCommentFromCapability）。 */
    Map<String, Object> addTaskComment(String tenantId, Long userId, String userName, Long taskId,
                                       String content);

    /** 删除任务（task.delete，复用 OaTaskService#deleteTaskFromCapability）。 */
    Map<String, Object> deleteTask(String tenantId, Long userId, String userName, Long taskId);

    /** 添加任务成员（task.member.add，复用 OaTaskService#addTaskMemberFromCapability）。 */
    Map<String, Object> addTaskMember(String tenantId, Long userId, String userName, Long taskId,
                                      Long memberUserId);

    /** 更新任务（task.update，复用 OaTaskService#updateTaskFromCapability）。 */
    Map<String, Object> updateTask(String tenantId, Long userId, String userName, Long taskId,
                                   String title, String description, Integer status, Integer priority,
                                   Integer progress, String dueDate);

    /**
     * 统一 Action Manifest 入口（D1-03-01）：经注册/发现/Schema 校验/五级风险/HITL/幂等/审计闸门后，
     * 委派确定性领域服务执行；原有方法保持兼容，不绕过本入口。
     */
    Map<String, Object> invokeAction(String tenantId, Long userId, String actionCode, String version,
                                     Map<String, Object> args, String requestKey, boolean agent,
                                     String confirmCode, Boolean dryRun);
}