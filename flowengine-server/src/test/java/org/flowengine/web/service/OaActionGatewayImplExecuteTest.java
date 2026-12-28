package org.flowengine.web.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.dev33.satoken.stp.StpUtil;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.flowengine.application.form.dto.FormDesignVO;
import org.flowengine.application.form.service.FormDesignApplicationService;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.infrastructure.capability.CapabilityRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

/** W0-01：统一执行器 execute 动作码 → 既有领域网关方法分派验收。 */
@Tag("local")
class OaActionGatewayImplExecuteTest {

    private static final String TENANT = "t1";
    private static final Long USER_ID = 1001L;

    private MockedStatic<StpUtil> stp;
    private MockedStatic<TenantHelper> tenant;
    private FormDesignApplicationService formDesignService;
    private OaActionGatewayImpl gateway;

    @BeforeEach
    void setUp() {
        stp = mockStatic(StpUtil.class);
        stp.when(StpUtil::getLoginIdDefaultNull).thenReturn(String.valueOf(USER_ID));
        tenant = mockStatic(TenantHelper.class);
        tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
        tenant.when(() -> TenantHelper.dynamic(anyString(), org.mockito.ArgumentMatchers.<Supplier<Object>>any()))
                .thenAnswer(inv -> ((Supplier<?>) inv.getArgument(1)).get());
        formDesignService = mock(FormDesignApplicationService.class);
        gateway = spy(newGateway(formDesignService));
    }

    @AfterEach
    void tearDown() {
        stp.close();
        tenant.close();
    }

    private static OaActionGatewayImpl newGateway(FormDesignApplicationService formDesignService) {
        return new OaActionGatewayImpl(
                null, // ProcessInstanceApplicationService
                null, // TaskApplicationService
                null, // FormDataSaveService
                null, // ImMessageApplicationService
                null, // HrAttRequestApplicationService
                null, // AttRequestEffectService
                null, // ObjectProvider<CollabTaskActionService>
                null, // FeFileOperationService
                formDesignService, // FormDesignApplicationService
                null, // FormTableDocApplicationService
                null, // PmProjectApplicationService
                null, // PmMemberApplicationService
                null, // PmIssueApplicationService
                null, // OaTaskService
                null, // OaTaskCommentService
                null, // OaTaskCheckItemService
                null, // ObjectiveApplicationService
                null, // KeyResultApplicationService
                null, // CheckinApplicationService
                null, // PlanApplicationService
                null, // CustomerApplicationService
                null, // OpportunityApplicationService
                null, // FollowupApplicationService
                null, // MeetingAppService
                null, // OaCalendarEventApplicationService
                null, // AssetCommandAppService
                null, // PurchaseAppService
                null, // StudioProjectApplicationService
                null, // StudioPageApplicationService
                null, // StudioVersionApplicationService
                null, // StudioQueryApplicationService
                null, // StudioCanvasApplicationService
                null, // StudioComponentApplicationService
                null, // StudioAssetApplicationService
                null, // StudioTemplateApplicationService
                null, // StudioTokenCollectionApplicationService
                null, // StudioVariableApplicationService
                null, // StudioEventApplicationService
                null, // StudioAiDraftApplicationService
                null, // CommunityService
                null, // SysNoticeApplicationService
                null, // StudioCommentApplicationService
                null, // StudioCollabApplicationService
                null, // StudioPreferenceApplicationService
                null, // StudioViewSessionApplicationService
                null  // StudioReleaseApplicationService
        );
    }

    private Map<String, Object> execute(String actionCode, Map<String, Object> args) {
        return gateway.execute(actionCode, args, TENANT, USER_ID);
    }

    // ==================== 协作任务 ====================

    @Test
    void collabTaskCreate_dispatchesToCreateCollabTask() {
        doReturn(Map.of("success", true)).when(gateway).createCollabTask(
                any(), any(), any(), any(), any(), any(), any(), any(), any());
        execute("collab.task.create", Map.of(
                "title", "任务", "description", "描述", "priority", 2,
                "ownerId", "3003", "dueDate", "2026-01-31 18:00", "projectId", "8"));
        verify(gateway).createCollabTask(eq(TENANT), eq(USER_ID), isNull(), eq("任务"), eq("描述"),
                eq(2), eq(3003L), eq("2026-01-31 18:00"), eq(8L));
    }

    @Test
    void collabTaskAssign_dispatchesToAssignCollabTask() {
        doReturn(Map.of("success", true)).when(gateway).assignCollabTask(
                any(), any(), any(), any(), any(), any());
        execute("collab.task.assign", Map.of(
                "taskId", "21", "executorId", "2002", "executorName", "张三"));
        verify(gateway).assignCollabTask(eq(TENANT), eq(USER_ID), isNull(), eq(21L), eq(2002L), eq("张三"));
    }

    @Test
    void collabTaskComplete_dispatchesToCompleteCollabTask() {
        doReturn(Map.of("success", true)).when(gateway).completeCollabTask(any(), any(), any(), any());
        execute("collab.task.complete", Map.of("taskId", "21"));
        verify(gateway).completeCollabTask(eq(TENANT), eq(USER_ID), isNull(), eq(21L));
    }

    @Test
    void collabTaskChecklistAdd_dispatchesToAddTaskCheckItem() {
        doReturn(Map.of("success", true)).when(gateway).addTaskCheckItem(
                any(), any(), any(), any(), any(), any(), any(), any());
        execute("collab.task.checklist.add", Map.of(
                "taskId", "21", "title", "检查项", "subTaskId", "22",
                "checkCycle", "WEEKLY", "dueDate", "2026-01-31"));
        verify(gateway).addTaskCheckItem(eq(TENANT), eq(USER_ID), isNull(), eq(21L), eq("检查项"),
                eq(22L), eq("WEEKLY"), eq("2026-01-31"));
    }

    @Test
    void collabTaskChecklistToggle_dispatchesToToggleTaskCheckItem() {
        doReturn(Map.of("success", true)).when(gateway).toggleTaskCheckItem(any(), any(), any(), any());
        execute("collab.task.checklist.toggle", Map.of("itemId", "23"));
        verify(gateway).toggleTaskCheckItem(eq(TENANT), eq(USER_ID), isNull(), eq(23L));
    }

    @Test
    void collabTaskCommentAdd_dispatchesToAddTaskComment() {
        doReturn(Map.of("success", true)).when(gateway).addTaskComment(
                any(), any(), any(), any(), any());
        execute("collab.task.comment.add", Map.of("taskId", "21", "content", "评论"));
        verify(gateway).addTaskComment(eq(TENANT), eq(USER_ID), isNull(), eq(21L), eq("评论"));
    }

    @Test
    void collabTaskDelete_dispatchesToDeleteTask() {
        doReturn(Map.of("success", true)).when(gateway).deleteTask(any(), any(), any(), any());
        execute("collab.task.delete", Map.of("id", "21"));
        verify(gateway).deleteTask(eq(TENANT), eq(USER_ID), isNull(), eq(21L));
    }

    @Test
    void collabTaskMemberAdd_dispatchesToAddTaskMember() {
        doReturn(Map.of("success", true)).when(gateway).addTaskMember(
                any(), any(), any(), any(), any());
        execute("collab.task.member.add", Map.of("taskId", "21", "userId", "2002"));
        verify(gateway).addTaskMember(eq(TENANT), eq(USER_ID), isNull(), eq(21L), eq(2002L));
    }

    @Test
    void collabTaskStatusUpdate_dispatchesToUpdateTaskStatus() {
        doReturn(Map.of("success", true)).when(gateway).updateTaskStatus(
                any(), any(), any(), any(), any(), any());
        execute("collab.task.status.update", Map.of("id", "21", "status", 3, "reason", "开始"));
        verify(gateway).updateTaskStatus(eq(TENANT), eq(USER_ID), isNull(), eq(21L), eq(3), eq("开始"));
    }

    @Test
    void collabTaskUpdate_dispatchesToUpdateTask() {
        doReturn(Map.of("success", true)).when(gateway).updateTask(
                any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
        execute("collab.task.update", Map.of(
                "id", "21", "title", "新标题", "description", "新描述", "status", 3,
                "priority", 2, "progress", 50, "dueDate", "2026-01-31 18:00"));
        verify(gateway).updateTask(eq(TENANT), eq(USER_ID), isNull(), eq(21L), eq("新标题"), eq("新描述"),
                eq(3), eq(2), eq(50), eq("2026-01-31 18:00"));
    }

    // ==================== 流程 ====================

    @Test
    void workflowInstanceStart_dispatchesToStartWorkflow() {
        doReturn(Map.of("success", true)).when(gateway).startWorkflow(
                any(), any(), any(), any(), any(), any());
        execute("workflow.instance.start", Map.of(
                "title", "申请", "procId", "p1", "procKey", "k1",
                "businessType", "leave", "variables", Map.of("days", 2)));
        verify(gateway).startWorkflow(eq(USER_ID), eq("p1"), eq("k1"), eq("申请"), eq("leave"),
                eq(Map.of("days", 2)));
    }

    @Test
    void workflowInstanceWithdraw_dispatchesToWithdrawProcess() {
        doReturn(Map.of("success", true)).when(gateway).withdrawProcess(any(), any(), any());
        execute("workflow.instance.withdraw", Map.of("instId", "inst-1", "opinion", "撤回"));
        verify(gateway).withdrawProcess(eq(USER_ID), eq("inst-1"), eq("撤回"));
    }

    @Test
    void workflowTaskApprove_dispatchesToApproveTask() {
        doReturn(Map.of("success", true)).when(gateway).approveTask(any(), any(), any(), any());
        execute("workflow.task.approve", Map.of(
                "taskId", "t1", "opinion", "同意", "variables", Map.of("k", "v")));
        verify(gateway).approveTask(eq(USER_ID), eq("t1"), eq("同意"), eq(Map.of("k", "v")));
    }

    @Test
    void workflowTaskReject_dispatchesToRejectTask() {
        doReturn(Map.of("success", true)).when(gateway).rejectTask(any(), any(), any());
        execute("workflow.task.reject", Map.of("taskId", "t1", "opinion", "驳回"));
        verify(gateway).rejectTask(eq(USER_ID), eq("t1"), eq("驳回"));
    }

    @Test
    void workflowTaskTransfer_dispatchesToTransferTask() {
        doReturn(Map.of("success", true)).when(gateway).transferTask(any(), any(), any());
        execute("workflow.task.transfer", Map.of("taskId", "t1", "targetUserId", "2002"));
        verify(gateway).transferTask(eq(USER_ID), eq("t1"), eq("2002"));
    }

    // ==================== 表单 ====================

    @Test
    void formDataSave_dispatchesToSaveFormDataWithDesignVersion() {
        FormDesignVO design = mock(FormDesignVO.class);
        when(design.getFormVersion()).thenReturn(3);
        when(formDesignService.getById(6)).thenReturn(design);
        doReturn(Map.of("success", true)).when(gateway).saveFormData(
                any(), any(), any(), anyInt(), any(), anyBoolean(), any());
        Map<String, Object> formData = Map.of("Fabc", "值");
        execute("form.data.save", Map.of(
                "formId", "6", "formData", formData, "draft", true, "bizKey", "biz-1"));
        verify(gateway).saveFormData(eq(TENANT), eq(USER_ID), eq("fd_6"), eq(3),
                eq(formData), eq(true), eq("biz-1"));
    }

    @Test
    void formDesignCreate_dispatchesToCreateFormDesign() {
        doReturn(Map.of("success", true)).when(gateway).createFormDesign(
                any(), any(), any(), any(), any(), any());
        execute("form.design.create", Map.of(
                "formName", "表单", "groupName", "组", "description", "说明", "content", "{}"));
        verify(gateway).createFormDesign(eq(TENANT), eq(USER_ID), eq("表单"), eq("组"),
                eq("说明"), eq("{}"));
    }

    @Test
    void formDesignDelete_dispatchesToDeleteFormDesign() {
        doReturn(Map.of("success", true)).when(gateway).deleteFormDesign(any(), any(), any());
        execute("form.design.delete", Map.of("id", "7"));
        verify(gateway).deleteFormDesign(eq(TENANT), eq(USER_ID), eq(7L));
    }

    @Test
    void formDesignPublish_dispatchesToPublishFormDesign() {
        doReturn(Map.of("success", true)).when(gateway).publishFormDesign(any(), any(), any());
        execute("form.design.publish", Map.of("id", "7"));
        verify(gateway).publishFormDesign(eq(TENANT), eq(USER_ID), eq(7L));
    }

    @Test
    void formDesignUpdate_dispatchesToUpdateFormDesign() {
        doReturn(Map.of("success", true)).when(gateway).updateFormDesign(
                any(), any(), any(), any(), any(), any());
        execute("form.design.update", Map.of(
                "id", "7", "formName", "新名", "description", "说明", "content", "{}"));
        verify(gateway).updateFormDesign(eq(TENANT), eq(USER_ID), eq(7L), eq("新名"),
                eq("说明"), eq("{}"));
    }

    @Test
    void formFieldVersionCreate_dispatchesToCreateFormFieldVersion() {
        doReturn(Map.of("success", true)).when(gateway).createFormFieldVersion(
                any(), any(), any(), anyBoolean(), any(), any(), any(), any());
        execute("form.field.version.create", Map.of(
                "formId", "7", "fieldProp", "prop", "versionName", "v1", "fieldContent", "{}"));
        verify(gateway).createFormFieldVersion(eq(TENANT), eq(USER_ID), isNull(), eq(false),
                eq("7"), eq("prop"), eq("v1"), eq("{}"));
    }

    // ==================== 文件 ====================

    @Test
    void fileDelete_dispatchesToDeleteFile() {
        doReturn(Map.of("success", true)).when(gateway).deleteFile(any(), any(), any());
        execute("file.delete", Map.of("id", "11"));
        verify(gateway).deleteFile(eq(TENANT), eq(USER_ID), eq(11L));
    }

    @Test
    void fileFolderCreate_dispatchesToCreateFileFolder() {
        doReturn(Map.of("success", true)).when(gateway).createFileFolder(
                any(), any(), any(), any(), any());
        execute("file.folder.create", Map.of("folderName", "文件夹", "parentId", "5"));
        verify(gateway).createFileFolder(eq(TENANT), eq(USER_ID), isNull(), eq("文件夹"), eq(5L));
    }

    @Test
    void fileMove_dispatchesToMoveFile() {
        doReturn(Map.of("success", true)).when(gateway).moveFile(any(), any(), any(), any());
        execute("file.move", Map.of("id", "11", "parentId", "5"));
        verify(gateway).moveFile(eq(TENANT), eq(USER_ID), eq(11L), eq(5L));
    }

    @Test
    void fileMove_emptyParentIdMeansRoot() {
        doReturn(Map.of("success", true)).when(gateway).moveFile(any(), any(), any(), any());
        execute("file.move", Map.of("id", "11", "parentId", ""));
        verify(gateway).moveFile(eq(TENANT), eq(USER_ID), eq(11L), isNull());
    }

    @Test
    void fileRename_dispatchesToRenameFile() {
        doReturn(Map.of("success", true)).when(gateway).renameFile(any(), any(), any(), any());
        execute("file.rename", Map.of("id", "11", "fileName", "新名"));
        verify(gateway).renameFile(eq(TENANT), eq(USER_ID), eq(11L), eq("新名"));
    }

    // ==================== 日程 / 会议 / 信息 / IM / 设计 ====================

    @Test
    void calendarEventCreate_dispatchesToCreateCalendarEvent() {
        doReturn(Map.of("success", true)).when(gateway).createCalendarEvent(
                any(), any(), any(), any(), any(), any(), any(), any());
        execute("calendar.event.create", Map.of(
                "title", "日程", "startTime", "2026-01-01 09:00", "endTime", "2026-01-01 10:00",
                "content", "内容", "location", "会议室", "allDay", true));
        verify(gateway).createCalendarEvent(eq(TENANT), eq(USER_ID), eq("日程"),
                eq("2026-01-01 09:00"), eq("2026-01-01 10:00"), eq("内容"), eq("会议室"), eq(true));
    }

    @Test
    void meetingCreate_dispatchesToCreateMeeting() {
        doReturn(Map.of("success", true)).when(gateway).createMeeting(
                any(), any(), any(), any(), any(), any(), any(), any(), any());
        execute("meeting.create", Map.of(
                "title", "会议", "useDate", "2026-01-02", "startTime", "09:00",
                "endTime", "10:00", "content", "说明", "type", "regular"));
        verify(gateway).createMeeting(eq(TENANT), eq(USER_ID), isNull(), eq("会议"),
                eq("2026-01-02"), eq("09:00"), eq("10:00"), eq("说明"), eq("regular"));
    }

    @Test
    void meetingCancel_dispatchesToCancelMeeting() {
        doReturn(Map.of("success", true)).when(gateway).cancelMeeting(any(), any(), any(), any());
        execute("meeting.cancel", Map.of("id", "13"));
        verify(gateway).cancelMeeting(eq(TENANT), eq(USER_ID), isNull(), eq(13L));
    }

    @Test
    void meetingParticipantReply_dispatchesToReplyMeeting() {
        doReturn(Map.of("success", true)).when(gateway).replyMeeting(any(), any(), any(), any());
        execute("meeting.participant.reply", Map.of("id", "13", "reply", "accepted"));
        verify(gateway).replyMeeting(eq(TENANT), eq(USER_ID), eq(13L), eq("accepted"));
    }

    @Test
    void imMessageSend_dispatchesToSendImMessage() {
        doReturn(Map.of("success", true)).when(gateway).sendImMessage(
                any(), any(), any(), any(), any());
        execute("im.message.send", Map.of("toUserId", "2002", "content", "你好"));
        verify(gateway).sendImMessage(eq(TENANT), eq(USER_ID), eq("1001"), eq("2002"), eq("你好"));
    }

    @Test
    void infoArticleCreate_dispatchesToCreateInfoArticle() {
        doReturn(Map.of("success", true)).when(gateway).createInfoArticle(
                any(), any(), any(), any(), any());
        execute("info.article.create", Map.of("title", "标题", "content", "正文"));
        verify(gateway).createInfoArticle(eq(TENANT), eq(USER_ID), eq("1001"), eq("标题"), eq("正文"));
    }

    @Test
    void infoArticleUpdate_dispatchesToUpdateInfoArticle() {
        doReturn(Map.of("success", true)).when(gateway).updateInfoArticle(
                any(), any(), any(), any(), any());
        execute("info.article.update", Map.of("id", "12", "title", "新标题", "content", "新正文"));
        verify(gateway).updateInfoArticle(eq(TENANT), eq(USER_ID), eq(12L), eq("新标题"), eq("新正文"));
    }

    @Test
    void studioPageCreate_dispatchesToCreateStudioPage() {
        doReturn(Map.of("success", true)).when(gateway).createStudioPage(
                any(), any(), any(), any(), any(), any());
        execute("studio.page.create", Map.of(
                "projectId", "14", "pageName", "页面", "width", 800, "height", 600));
        verify(gateway).createStudioPage(eq(TENANT), eq(USER_ID), eq(14L), eq("页面"), eq(800), eq(600));
    }

    @Test
    void studioProjectCreate_dispatchesToCreateStudioProject() {
        doReturn(Map.of("success", true)).when(gateway).createStudioProject(
                any(), any(), any(), any(), any());
        execute("studio.project.create", Map.of(
                "projectName", "项目", "projectType", "web", "description", "描述"));
        verify(gateway).createStudioProject(eq(TENANT), eq(USER_ID), eq("项目"), eq("web"), eq("描述"));
    }

    // ==================== 参数缺失 / 只读 / 未接线 ====================

    @Test
    void missingRequiredParam_throwsIllegalArgumentWithActionCode() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> execute("workflow.task.transfer", Map.of("taskId", "t1")));
        assertTrue(e.getMessage().contains("workflow.task.transfer"));
        assertTrue(e.getMessage().contains("targetUserId"));
    }

    @Test
    void missingNumericId_throwsIllegalArgumentWithActionCode() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> execute("file.delete", Map.of()));
        assertTrue(e.getMessage().contains("file.delete"));
        assertTrue(e.getMessage().contains("id"));
    }

    @Test
    void readAction_stillThrowsReadDirect() {
        IllegalStateException legacy = assertThrows(IllegalStateException.class,
                () -> execute("meeting.list", Map.of()));
        assertTrue(legacy.getMessage().contains("[ACTION_READ_DIRECT]"));
        IllegalStateException stillDirect = assertThrows(IllegalStateException.class,
                () -> execute("studio.page.list", Map.of()));
        assertTrue(stillDirect.getMessage().contains("[ACTION_READ_DIRECT]"));
    }

    @Test
    void workflowReadActions_areNoLongerReadDirectAndDispatchToExtension() throws Exception {
        CapabilityRegistry registry = mock(CapabilityRegistry.class);
        Map<String, WaCapabilityHandler> handlers = new LinkedHashMap<>();
        for (String code : List.of("workflow.todo.list", "workflow.done.list",
                "workflow.initiated.list", "workflow.inst.detail")) {
            WaCapabilityHandler handler = mock(WaCapabilityHandler.class);
            when(registry.find(code)).thenReturn(handler);
            when(handler.execute(any(CapabilityContext.class), anyMap())).thenAnswer(inv -> {
                CapabilityContext ctx = inv.getArgument(0);
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("dataReady", true);
                out.put("sourceRefs", List.of(Map.of("type", "query", "id", code)));
                out.put("seenTenant", ctx.tenantId());
                out.put("seenUser", ctx.userId());
                return out;
            });
            handlers.put(code, handler);
        }
        ObjectProvider<CapabilityRegistry> provider = new ObjectProvider<>() {
            @Override
            public CapabilityRegistry getObject() {
                return registry;
            }

            @Override
            public CapabilityRegistry getIfAvailable() {
                return registry;
            }
        };
        registerExtensions(new WorkflowReadActionExtension(provider));

        for (String code : handlers.keySet()) {
            Map<String, Object> result = execute(code, Map.of("limit", 5));
            assertEquals(Boolean.TRUE, result.get("dataReady"), code + " 应带 dataReady");
            assertTrue(((List<?>) result.get("sourceRefs")).size() == 1, code + " 应带 sourceRefs");
            assertEquals(TENANT, result.get("seenTenant"), code + " 应透传当前租户");
            assertEquals(USER_ID, result.get("seenUser"), code + " 应透传当前员工");
            verify(handlers.get(code)).execute(any(CapabilityContext.class), eq(Map.of("limit", 5)));
        }
    }

    @Test
    void workflowReadAction_crossTenantRequestRejected() throws Exception {
        CapabilityRegistry registry = mock(CapabilityRegistry.class);
        ObjectProvider<CapabilityRegistry> provider = new ObjectProvider<>() {
            @Override
            public CapabilityRegistry getObject() {
                return registry;
            }

            @Override
            public CapabilityRegistry getIfAvailable() {
                return registry;
            }
        };
        registerExtensions(new WorkflowReadActionExtension(provider));
        ServiceException e = assertThrows(ServiceException.class,
                () -> gateway.execute("workflow.todo.list", Map.of(), "other-tenant", USER_ID));
        assertTrue(e.getMessage().contains("[TENANT_CROSS_DENIED]"));
    }

    @Test
    void orgReadAction_skipsReadDirectAndFallsToExtensionDispatch() {
        // 组织域只读已移出直供名单：无扩展注册时落到扩展分派并显式报 ACTION_EXECUTOR_NOT_WIRED
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> execute("org.dept.query", Map.of()));
        assertTrue(e.getMessage().contains("[ACTION_EXECUTOR_NOT_WIRED]"));
        assertTrue(e.getMessage().contains("org.dept.query"));
    }

    @Test
    void unknownAction_stillThrowsExecutorNotWired() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> execute("unknown.action.code", Map.of()));
        assertTrue(e.getMessage().contains("[ACTION_EXECUTOR_NOT_WIRED]"));
        assertTrue(e.getMessage().contains("unknown.action.code"));
    }

    // ==================== 身份一致性（回归：loginId 带 userType 前缀不得误判为代他人执行） ====================

    @Test
    void loginIdWithUserTypePrefix_shouldNotBlockOwnWrite() {
        // 本项目真实登录态 loginId 形如 sys_user:1001，业务侧传裸 userId；此前直接比较导致全部写动作失败
        stp.when(StpUtil::getLoginIdDefaultNull).thenReturn("sys_user:" + USER_ID);
        doReturn(Map.of("success", true)).when(gateway).completeCollabTask(any(), any(), any(), any());
        execute("collab.task.complete", Map.of("taskId", "21"));
        verify(gateway).completeCollabTask(eq(TENANT), eq(USER_ID), isNull(), eq(21L));
    }

    @Test
    void loginIdOfAnotherUser_shouldStillBeRejected() {
        stp.when(StpUtil::getLoginIdDefaultNull).thenReturn("sys_user:2002");
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> execute("collab.task.complete", Map.of("taskId", "21")));
        assertTrue(e.getMessage().contains("OA 写操作必须以申请人本人身份确认执行"));
    }

    // ==================== 领域扩展点分派（84 条规划态契约接入） ====================

    private void registerExtensions(ActionExecutorExtension... extensions) throws Exception {
        java.lang.reflect.Field field = OaActionGatewayImpl.class.getDeclaredField("actionExtensions");
        field.setAccessible(true);
        field.set(gateway, java.util.List.of(extensions));
    }

    @Test
    void extensionDispatch_claimsActionAndReceivesRawArgs() throws Exception {
        ActionExecutorExtension ext = new ActionExecutorExtension() {
            @Override
            public boolean supports(String actionCode) {
                return "d30101.save".equals(actionCode);
            }

            @Override
            public Map<String, Object> execute(String actionCode, Map<String, Object> args,
                                               String tenantId, Long userId) {
                return Map.of("code", actionCode, "tenant", tenantId, "user", userId, "args", args);
            }
        };
        registerExtensions(ext);

        Map<String, Object> result = execute("d30101.save", Map.of("modelJson", "{}"));

        org.junit.jupiter.api.Assertions.assertEquals("d30101.save", result.get("code"));
        org.junit.jupiter.api.Assertions.assertEquals(TENANT, result.get("tenant"));
        org.junit.jupiter.api.Assertions.assertEquals(USER_ID, result.get("user"));
        org.junit.jupiter.api.Assertions.assertEquals(Map.of("modelJson", "{}"), result.get("args"));
    }

    @Test
    void extensionDispatch_ignoresUnsupportedAndKeepsNotWiredError() throws Exception {
        ActionExecutorExtension ext = new ActionExecutorExtension() {
            @Override
            public boolean supports(String actionCode) {
                return "d30101.save".equals(actionCode);
            }

            @Override
            public Map<String, Object> execute(String actionCode, Map<String, Object> args,
                                               String tenantId, Long userId) {
                return Map.of("ok", true);
            }
        };
        registerExtensions(ext);

        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> execute("still.unknown.action", Map.of()));
        assertTrue(e.getMessage().contains("[ACTION_EXECUTOR_NOT_WIRED]"));
    }
}
