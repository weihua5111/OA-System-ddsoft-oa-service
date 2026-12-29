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

    /** 更新设计项目（studio.project.update，复用 StudioProjectApplicationService#updateOwned）。 */
    Map<String, Object> updateStudioProject(String tenantId, Long userId, boolean admin, Long projectId,
                                            Integer revision, String projectName, String projectType,
                                            String description, String coverUrl);

    /** 保存设计页面（studio.page.update，复用 StudioPageApplicationService#updateOwned）。 */
    Map<String, Object> updateStudioPage(String tenantId, Long userId, boolean admin, Long pageId,
                                         Integer revision, String pageName, Integer width, Integer height,
                                         String background, String content);

    /** 差量保存设计页面（studio.page.patch，复用 StudioPageApplicationService#patchOwned）。 */
    Map<String, Object> patchStudioPage(String tenantId, Long userId, boolean admin, Long pageId,
                                        Integer revision, List<Map<String, Object>> upserts,
                                        List<String> deletes, Map<String, Object> view);

    /** 创建页面版本快照（studio.version.create，复用 StudioVersionApplicationService#createSnapshotOwned）。 */
    Map<String, Object> createStudioVersion(String tenantId, Long userId, boolean admin, Long projectId,
                                            Long pageId, String versionLabel);

    /** 恢复页面版本（studio.version.restore，复用 StudioVersionApplicationService#restoreOwned）。 */
    Map<String, Object> restoreStudioVersion(String tenantId, Long userId, boolean admin, Long versionId);

    /** 设计项目列表（studio.project.list，复用 StudioQueryApplicationService#listProjects）。 */
    Map<String, Object> listStudioProjects(String tenantId, Long userId, String keyword, Integer limit);

    /** 设计项目详情（studio.project.detail，复用 StudioQueryApplicationService#getProjectDetail）。 */
    Map<String, Object> getStudioProjectDetail(String tenantId, Long userId, boolean admin, Long projectId);

    /** 设计页面列表（studio.page.list，复用 StudioQueryApplicationService#listPages）。 */
    Map<String, Object> listStudioPages(String tenantId, Long userId, boolean admin, Long projectId, Integer limit);

    /** 设计页面详情（studio.page.detail，复用 StudioQueryApplicationService#getPageDetail）。 */
    Map<String, Object> getStudioPageDetail(String tenantId, Long userId, boolean admin, Long projectId, Long pageId);

    /** 设计组件列表（studio.component.list，复用 StudioQueryApplicationService#listComponents）。 */
    Map<String, Object> listStudioComponents(String tenantId, Long userId, boolean admin, Long projectId,
                                             Integer limit);

    /** 设计素材列表（studio.asset.list，复用 StudioQueryApplicationService#listAssets）。 */
    Map<String, Object> listStudioAssets(String tenantId, Long userId, boolean admin, Long projectId, Integer limit);

    /** 设计版本列表（studio.version.list，复用 StudioQueryApplicationService#listVersions）。 */
    Map<String, Object> listStudioVersions(String tenantId, Long userId, boolean admin, Long projectId,
                                           Integer limit);

    /** 设计画布列表（studio.canvas.list）。 */
    Map<String, Object> listStudioCanvases(String tenantId, Long userId, boolean admin, Long projectId,
                                           Integer limit);

    /** 新建画布（studio.canvas.create，WRITE）。 */
    Map<String, Object> createStudioCanvas(String tenantId, Long userId, boolean admin, Long projectId,
                                           String canvasName, Integer width, Integer height, String background);

    /** 更新画布（studio.canvas.update，WRITE）。 */
    Map<String, Object> updateStudioCanvas(String tenantId, Long userId, boolean admin, Long canvasId,
                                           Integer revision, String canvasName, Integer width, Integer height,
                                           String background);

    /** 画布排序（studio.canvas.sort，WRITE）。 */
    Map<String, Object> sortStudioCanvas(String tenantId, Long userId, boolean admin,
                                         List<Map<String, Object>> orders);

    /** 删除画布（studio.canvas.delete，WRITE）。 */
    Map<String, Object> deleteStudioCanvas(String tenantId, Long userId, boolean admin, List<String> ids);

    /** 组件详情（studio.component.detail）。 */
    Map<String, Object> getStudioComponentDetail(String tenantId, Long userId, boolean admin, Long componentId);

    /** 创建组件（studio.component.create，WRITE）。 */
    Map<String, Object> createStudioComponent(String tenantId, Long userId, boolean admin, Long projectId,
                                              String componentName, String mainNodeId, String description,
                                              String variantValues, String propDefs);

    /** 更新组件（studio.component.update，WRITE）。 */
    Map<String, Object> updateStudioComponent(String tenantId, Long userId, boolean admin, Long componentId,
                                              String componentName, String mainNodeId, String description,
                                              String variantValues, String propDefs);

    /** 删除组件（studio.component.delete，WRITE）。 */
    Map<String, Object> deleteStudioComponent(String tenantId, Long userId, boolean admin, List<String> ids);

    /** 登记素材（studio.asset.register，WRITE）。 */
    Map<String, Object> registerStudioAsset(String tenantId, Long userId, boolean admin, Long projectId,
                                            String assetName, String assetType, String mimeType, String fileUrl,
                                            Long fileSize, Integer width, Integer height);

    /** 删除素材（studio.asset.delete，WRITE）。 */
    Map<String, Object> deleteStudioAsset(String tenantId, Long userId, boolean admin, List<String> ids);

    /** 本地模板列表（studio.template.list）。 */
    Map<String, Object> listStudioTemplates(String tenantId, Long userId, String scope, String keyword,
                                            Integer limit);

    /** 另存本地模板（studio.template.create，WRITE）。 */
    Map<String, Object> createStudioTemplate(String tenantId, Long userId, boolean admin, String name,
                                             String scope, String description, String cover, String content);

    /** 删除本地模板（studio.template.delete，WRITE）。 */
    Map<String, Object> deleteStudioTemplate(String tenantId, Long userId, boolean admin, List<String> ids);

    /** 变量集合列表（studio.token.collection.list）。 */
    Map<String, Object> listStudioTokenCollections(String tenantId, Long userId, boolean admin, Long projectId,
                                                   Integer limit);

    /** 创建变量集合（studio.token.collection.create，WRITE）。 */
    Map<String, Object> createStudioTokenCollection(String tenantId, Long userId, boolean admin, Long projectId,
                                                    String collectionName, String modes, String tokens);

    /** 更新变量集合（studio.token.collection.update，WRITE）。 */
    Map<String, Object> updateStudioTokenCollection(String tenantId, Long userId, boolean admin, Long collectionId,
                                                    String collectionName, String modes, String tokens);

    /** 删除变量集合（studio.token.collection.delete，WRITE）。 */
    Map<String, Object> deleteStudioTokenCollection(String tenantId, Long userId, boolean admin, List<String> ids);

    /** 变量列表（studio.variable.list）：pageId 为空查询项目全局变量。 */
    Map<String, Object> listStudioVariables(String tenantId, Long userId, boolean admin, Long projectId, Long pageId,
                                            Integer limit);

    /** 批量保存变量（studio.variable.save，WRITE）：upserts + deleteIds。 */
    Map<String, Object> saveStudioVariables(String tenantId, Long userId, boolean admin, Long projectId, Long pageId,
                                            List<Map<String, Object>> upserts, List<String> deleteIds);

    /** 事件列表（studio.event.list）：pageId 为空查询项目事件。 */
    Map<String, Object> listStudioEvents(String tenantId, Long userId, boolean admin, Long projectId, Long pageId,
                                         Integer limit);

    /** 批量保存事件（studio.event.save，WRITE）：upserts + deleteIds。 */
    Map<String, Object> saveStudioEvents(String tenantId, Long userId, boolean admin, Long projectId, Long pageId,
                                         List<Map<String, Object>> upserts, List<String> deleteIds);

    /** AI 草稿列表（studio.ai.draft.list）。 */
    Map<String, Object> listStudioAiDrafts(String tenantId, Long userId, boolean admin, Long pageId, Integer limit);

    /** AI 草稿详情（studio.ai.draft.detail）。 */
    Map<String, Object> getStudioAiDraft(String tenantId, Long userId, boolean admin, Long draftId);

    /** 应用 AI 草稿（studio.ai.draft.apply，WRITE）：页面补丁 + 前后版本快照。 */
    Map<String, Object> applyStudioAiDraft(String tenantId, Long userId, boolean admin, Long draftId,
                                           Integer expectedRevision, String versionLabel);

    /** 回退已应用的 AI 草稿（studio.ai.draft.rollback，WRITE）：恢复到应用前快照。 */
    Map<String, Object> rollbackStudioAiDraft(String tenantId, Long userId, boolean admin, Long draftId);

    /** 评论列表（studio.comment.list）。 */
    Map<String, Object> listStudioComments(String tenantId, Long userId, boolean admin, Long projectId, Long pageId);

    /** 新增评论/回复（studio.comment.add，WRITE）。 */
    Map<String, Object> addStudioComment(String tenantId, Long userId, boolean admin, Long projectId, Long pageId,
                                         Long parentId, String nodeId, String content,
                                         java.math.BigDecimal posX, java.math.BigDecimal posY, String resolved);

    /** 更新评论（studio.comment.update，WRITE）。 */
    Map<String, Object> updateStudioComment(String tenantId, Long userId, boolean admin, Long commentId,
                                            String content, String resolved);

    /** 删除评论（studio.comment.delete，WRITE）：顶层评论连带回复。 */
    Map<String, Object> deleteStudioComments(String tenantId, Long userId, boolean admin, List<Long> ids);

    /** 项目成员列表（studio.collab.member.list）。 */
    Map<String, Object> listStudioCollabMembers(String tenantId, Long userId, boolean admin, Long projectId);

    /** 修改成员角色（studio.collab.member.role，WRITE）：仅项目所有者/管理员。 */
    Map<String, Object> setStudioCollabMemberRole(String tenantId, Long userId, boolean admin, Long projectId,
                                                  String targetUserId, String role);

    /** 生成/重置分享链接（studio.collab.share，WRITE）：仅项目所有者/管理员。 */
    Map<String, Object> createStudioShareLink(String tenantId, Long userId, boolean admin, Long projectId,
                                              String permission);

    /** 读取视口会话（studio.view.get）。 */
    Map<String, Object> getStudioViewSession(String tenantId, Long userId, boolean admin, Long projectId,
                                             Long pageId);

    /** 保存视口会话（studio.view.save，WRITE）。 */
    Map<String, Object> saveStudioViewSession(String tenantId, Long userId, boolean admin, Long projectId, Long pageId,
                                              java.math.BigDecimal x, java.math.BigDecimal y,
                                              java.math.BigDecimal zoom);

    /** 读取用户偏好（studio.preference.user.list）。 */
    Map<String, Object> listStudioUserPreferences(String tenantId, Long userId);

    /** 保存用户偏好（studio.preference.user.save，WRITE；值为 null 删除）。 */
    Map<String, Object> saveStudioUserPreferences(String tenantId, Long userId, Map<String, String> prefs);

    /** 读取项目偏好（studio.preference.project.list）。 */
    Map<String, Object> listStudioProjectPreferences(String tenantId, Long userId, boolean admin, Long projectId);

    /** 保存项目偏好（studio.preference.project.save，WRITE；值为 null 删除）。 */
    Map<String, Object> saveStudioProjectPreferences(String tenantId, Long userId, boolean admin, Long projectId,
                                                     Map<String, String> prefs);

    /** 发布/导出审计列表（studio.release.list）。 */
    Map<String, Object> listStudioReleases(String tenantId, Long userId, boolean admin, Long projectId,
                                           String kind, Integer limit);

    /** 发布/导出记录详情（studio.release.detail，含快照）。 */
    Map<String, Object> getStudioRelease(String tenantId, Long userId, boolean admin, Long releaseId);

    /** 创建发布/导出记录（studio.release.create，WRITE）。 */
    Map<String, Object> createStudioRelease(String tenantId, Long userId, boolean admin, Long projectId,
                                            String kind, String releaseLabel, Long pageId);

    /** 回退到发布快照（studio.release.rollback，WRITE）。 */
    Map<String, Object> rollbackStudioRelease(String tenantId, Long userId, boolean admin, Long releaseId);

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

    /**
     * 在指定租户内以申请人身份执行（run-as）：绑定申请人 LoginUser 覆盖 LoginHelper 的当前身份，
     * 供 Agent Run 后台线程与「审批通过后由审批人触发、以申请人身份执行」的场景使用；退出即恢复原身份。
     */
    <T> T runAsApplicant(String tenantId, Long applicantUserId, java.util.function.Supplier<T> work);

    /**
     * Agent Run 服务端确认/审批通过后的写动作执行入口：仍走 Action Gateway 的登录/权限/Policy/
     * agent_allowed/Schema/幂等/执行/Outbox/审计全部闸门，但跳过网关自身 sys_action_hitl 闸门，
     * 改由服务端确认台帐（fe_ai_approval，见 WaRunConfirmationPort）校验；
     * 确认记录缺失或不一致返回 ACTION_APPROVAL_REQUIRED。原有 invokeAction 行为保持不变。
     */
    Map<String, Object> invokeActionRunConfirmed(String tenantId, Long applicantUserId, String actionCode,
                                                 String version, Map<String, Object> args, String requestKey,
                                                 boolean agent, String runCode, String stepId, String proposalId,
                                                 String idempotencyKey, Boolean dryRun);
}