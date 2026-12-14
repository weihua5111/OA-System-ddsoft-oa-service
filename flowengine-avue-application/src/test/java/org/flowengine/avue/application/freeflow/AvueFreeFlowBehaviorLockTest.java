package org.flowengine.avue.application.freeflow;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.avue.domain.model.entity.FreeFlowCc;
import org.flowengine.avue.domain.model.entity.FreeFlowInst;
import org.flowengine.avue.domain.model.entity.FreeFlowTask;
import org.flowengine.avue.domain.repository.FreeFlowRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 自由流 apply / handle / todo / trace 行为锁定（重构前基线）。
 * <p>
 * 意图：把纯规则收进实体之前，先钉死服务层现状——校验文案与抛出顺序
 * （登录用户→配置ID→业务定位→收件人；任务态→处理人→实例态→指针→动作白名单）、
 * 创建缺省（status=open、seq=收件人数、棒次 1..N、pending/readFlag=0、抄送 taskId=null）、
 * 收件人归一化（trim+去空白+去重保序）、转交/退回接班人解析、CAS 失败文案。
 * 只 Mock 仓储与登录上下文，不连真实库。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class AvueFreeFlowBehaviorLockTest {

    @Mock
    private FreeFlowRepository freeFlowRepository;

    @InjectMocks
    private AvueFreeFlowApplicationService service;

    private MockedStatic<LoginHelper> loginHelper;

    @BeforeEach
    void mockLogin() {
        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserIdStr).thenReturn("U1");
        loginHelper.when(LoginHelper::getNickName).thenReturn("张三");
    }

    @AfterEach
    void closeLogin() {
        loginHelper.close();
    }

    /** saveInst 模拟雪花主键回填 */
    private void stubSaveInst(long id) {
        doAnswer(inv -> {
            inv.getArgument(0, FreeFlowInst.class).setId(id);
            return null;
        }).when(freeFlowRepository).saveInst(any());
    }

    /** saveTasks 模拟批量主键回填（baseId 起递增） */
    private void stubSaveTasks(long baseId) {
        doAnswer(inv -> {
            List<FreeFlowTask> tasks = inv.getArgument(0);
            for (int i = 0; i < tasks.size(); i++) {
                tasks.get(i).setId(baseId + i);
            }
            return null;
        }).when(freeFlowRepository).saveTasks(anyList());
    }

    private static FreeFlowInst openInst(Long id, String starter, Long currentTaskId, int seq) {
        return new FreeFlowInst().setId(id).setStarter(starter).setStatus("open")
                .setCurrentTaskId(currentTaskId).setSeq(seq);
    }

    private static FreeFlowTask pendingTask(Long id, Long instId, int seq, String handlerId) {
        return new FreeFlowTask().setId(id).setInstId(instId).setSeq(seq)
                .setHandlerId(handlerId).setAction("pending");
    }

    // ==================== apply：发起 ====================

    @Test
    void 发起成功_实例缺省与首棒队列及实例级抄送() {
        stubSaveInst(100L);
        stubSaveTasks(101L);
        when(freeFlowRepository.casAdvanceInstance(eq(100L), isNull(), eq(101L), isNull(), isNull(), isNull()))
                .thenReturn(true);

        Map<String, Object> result = service.apply(7L, "bt", "9", "标题",
                List.of(" u1 ", "u1", "u2"), List.of("c1", "c1"));

        assertEquals("100", result.get("instId"));
        assertEquals("101", result.get("firstTaskId"));

        ArgumentCaptor<FreeFlowInst> inst = ArgumentCaptor.forClass(FreeFlowInst.class);
        verify(freeFlowRepository).saveInst(inst.capture());
        assertEquals(7L, inst.getValue().getConfigId());
        assertEquals("bt", inst.getValue().getBizTable());
        assertEquals("9", inst.getValue().getBizId());
        assertEquals("标题", inst.getValue().getTitle());
        assertEquals("U1", inst.getValue().getStarter());
        assertEquals("张三", inst.getValue().getStarterName());
        assertEquals("open", inst.getValue().getStatus());
        // seq 水位线=去重后的收件人数
        assertEquals(2, inst.getValue().getSeq());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<FreeFlowTask>> tasks = ArgumentCaptor.forClass(List.class);
        verify(freeFlowRepository).saveTasks(tasks.capture());
        assertEquals(2, tasks.getValue().size());
        assertEquals(100L, tasks.getValue().get(0).getInstId());
        assertEquals(1, tasks.getValue().get(0).getSeq());
        assertEquals("u1", tasks.getValue().get(0).getHandlerId());
        assertEquals("pending", tasks.getValue().get(0).getAction());
        assertEquals(0, tasks.getValue().get(0).getReadFlag());
        assertEquals(2, tasks.getValue().get(1).getSeq());
        assertEquals("u2", tasks.getValue().get(1).getHandlerId());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<FreeFlowCc>> ccs = ArgumentCaptor.forClass(List.class);
        verify(freeFlowRepository).saveCcs(ccs.capture());
        assertEquals(1, ccs.getValue().size());
        FreeFlowCc cc = ccs.getValue().get(0);
        assertEquals(100L, cc.getInstId());
        assertNull(cc.getTaskId());
        assertEquals("c1", cc.getUserId());
        assertEquals(0, cc.getReadFlag());
        assertEquals(0, cc.getDelFlag());
    }

    @Test
    void 发起校验_登录用户缺失先于配置ID() {
        loginHelper.when(LoginHelper::getUserIdStr).thenReturn(null);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.apply(null, "bt", "9", "t", List.of("u1"), null));
        assertEquals("无法获取当前登录用户", e.getMessage());
    }

    @Test
    void 发起校验_登录用户空白同文案() {
        loginHelper.when(LoginHelper::getUserIdStr).thenReturn("  ");
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.apply(7L, "bt", "9", "t", List.of("u1"), null));
        assertEquals("无法获取当前登录用户", e.getMessage());
    }

    @Test
    void 发起校验_配置ID为空() {
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.apply(null, "bt", "9", "t", List.of("u1"), null));
        assertEquals("配置ID不能为空", e.getMessage());
    }

    @Test
    void 发起校验_配置ID先于业务定位() {
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.apply(null, " ", "9", "t", List.of("u1"), null));
        assertEquals("配置ID不能为空", e.getMessage());
    }

    @Test
    void 发起校验_业务表或业务ID缺失同文案() {
        assertEquals("业务数据定位信息缺失", assertThrows(ServiceException.class,
                () -> service.apply(7L, " ", "9", "t", List.of("u1"), null)).getMessage());
        assertEquals("业务数据定位信息缺失", assertThrows(ServiceException.class,
                () -> service.apply(7L, "bt", null, "t", List.of("u1"), null)).getMessage());
    }

    @Test
    void 发起校验_业务定位先于收件人() {
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.apply(7L, null, "9", "t", null, null));
        assertEquals("业务数据定位信息缺失", e.getMessage());
    }

    @Test
    void 发起校验_收件人null或全空白拒绝() {
        assertEquals("收件人至少选择 1 人", assertThrows(ServiceException.class,
                () -> service.apply(7L, "bt", "9", "t", null, null)).getMessage());
        assertEquals("收件人至少选择 1 人", assertThrows(ServiceException.class,
                () -> service.apply(7L, "bt", "9", "t", List.of(" ", ""), null)).getMessage());
    }

    @Test
    void 发起_收件人trim去空白去重保序() {
        stubSaveInst(100L);
        stubSaveTasks(101L);
        when(freeFlowRepository.casAdvanceInstance(any(), any(), any(), any(), any(), any()))
                .thenReturn(true);

        service.apply(7L, "bt", "9", "t",
                java.util.Arrays.asList(" u2 ", "u1", "u2", null, "  ", "u1"), null);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<FreeFlowTask>> tasks = ArgumentCaptor.forClass(List.class);
        verify(freeFlowRepository).saveTasks(tasks.capture());
        assertEquals(2, tasks.getValue().size());
        assertEquals("u2", tasks.getValue().get(0).getHandlerId());
        assertEquals("u1", tasks.getValue().get(1).getHandlerId());
        // 无抄送不落抄送行
        verify(freeFlowRepository, never()).saveCcs(anyList());
    }

    @Test
    void 发起_首棒指针CAS失败拒绝且不落抄送() {
        stubSaveInst(100L);
        stubSaveTasks(101L);
        when(freeFlowRepository.casAdvanceInstance(any(), any(), any(), any(), any(), any()))
                .thenReturn(false);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.apply(7L, "bt", "9", "t", List.of("u1"), List.of("c1")));
        assertEquals("流程初始化失败，请重试", e.getMessage());
        verify(freeFlowRepository, never()).saveCcs(anyList());
    }

    // ==================== handle：办理 ====================

    private void stubHandleBase() {
        when(freeFlowRepository.getTask(10L)).thenReturn(pendingTask(10L, 1L, 1, "U1"));
        when(freeFlowRepository.getInst(1L)).thenReturn(openInst(1L, "U1", 10L, 2));
    }

    @Test
    void 办理校验_任务不存在或已处理同文案() {
        when(freeFlowRepository.getTask(10L)).thenReturn(null);
        assertEquals("任务不存在或已处理", assertThrows(ServiceException.class,
                () -> service.handle(10L, "approved", null, null, null)).getMessage());

        FreeFlowTask done = pendingTask(10L, 1L, 1, "U1").setAction("approved");
        when(freeFlowRepository.getTask(10L)).thenReturn(done);
        assertEquals("任务不存在或已处理", assertThrows(ServiceException.class,
                () -> service.handle(10L, "approved", null, null, null)).getMessage());
    }

    @Test
    void 办理校验_非当前处理人拒绝() {
        when(freeFlowRepository.getTask(10L)).thenReturn(pendingTask(10L, 1L, 1, "U2"));
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.handle(10L, "approved", null, null, null));
        assertEquals("只有当前处理人可以办理该任务", e.getMessage());
    }

    @Test
    void 办理校验_实例不存在或已结束同文案() {
        when(freeFlowRepository.getTask(10L)).thenReturn(pendingTask(10L, 1L, 1, "U1"));
        when(freeFlowRepository.getInst(1L)).thenReturn(null);
        assertEquals("流程不存在或已结束", assertThrows(ServiceException.class,
                () -> service.handle(10L, "approved", null, null, null)).getMessage());

        when(freeFlowRepository.getInst(1L)).thenReturn(openInst(1L, "U1", 10L, 2).setStatus("done"));
        assertEquals("流程不存在或已结束", assertThrows(ServiceException.class,
                () -> service.handle(10L, "approved", null, null, null)).getMessage());
    }

    @Test
    void 办理校验_指针未指向该棒拒绝() {
        when(freeFlowRepository.getTask(10L)).thenReturn(pendingTask(10L, 1L, 1, "U1"));
        when(freeFlowRepository.getInst(1L)).thenReturn(openInst(1L, "U1", 99L, 2));
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.handle(10L, "approved", null, null, null));
        assertEquals("尚未轮到您处理", e.getMessage());
    }

    @Test
    void 办理校验_指针先于动作白名单() {
        when(freeFlowRepository.getTask(10L)).thenReturn(pendingTask(10L, 1L, 1, "U1"));
        when(freeFlowRepository.getInst(1L)).thenReturn(openInst(1L, "U1", 99L, 2));
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.handle(10L, "bogus", null, null, null));
        assertEquals("尚未轮到您处理", e.getMessage());
    }

    @Test
    void 办理校验_非法动作拒绝文案() {
        stubHandleBase();
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.handle(10L, "bogus", null, null, null));
        assertEquals("不支持的处理动作: bogus", e.getMessage());
    }

    @Test
    void 办理校验_null动作抛NPE() {
        // switch(null) 的既有语义：NPE 而非 ServiceException，逐字保留
        stubHandleBase();
        assertThrows(NullPointerException.class,
                () -> service.handle(10L, null, null, null, null));
    }

    @Test
    void 通过_有下一棒推进指针() {
        stubHandleBase();
        when(freeFlowRepository.finishTask(eq(10L), eq("approved"), eq("同意"), any())).thenReturn(true);
        when(freeFlowRepository.getNextPendingTask(1L, 1)).thenReturn(pendingTask(11L, 1L, 2, "U2"));
        when(freeFlowRepository.casAdvanceInstance(eq(1L), eq(10L), eq(11L), isNull(), isNull(), isNull()))
                .thenReturn(true);

        Map<String, Object> result = service.handle(10L, "approved", "同意", null, null);

        assertEquals("open", result.get("status"));
        assertEquals("11", result.get("currentTaskId"));
    }

    @Test
    void 通过_无下一棒实例完成() {
        stubHandleBase();
        when(freeFlowRepository.finishTask(eq(10L), eq("approved"), any(), any())).thenReturn(true);
        when(freeFlowRepository.getNextPendingTask(1L, 1)).thenReturn(null);
        when(freeFlowRepository.casAdvanceInstance(eq(1L), eq(10L), isNull(), isNull(), eq("done"), any()))
                .thenReturn(true);

        Map<String, Object> result = service.handle(10L, "approved", null, null, null);

        assertEquals("done", result.get("status"));
        assertEquals("", result.get("currentTaskId"));
    }

    @Test
    void 通过_finishTask并发失败拒绝() {
        stubHandleBase();
        when(freeFlowRepository.finishTask(eq(10L), eq("approved"), any(), any())).thenReturn(false);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.handle(10L, "approved", null, null, null));
        assertEquals("任务已被处理", e.getMessage());
        verify(freeFlowRepository, never()).casAdvanceInstance(any(), any(), any(), any(), any(), any());
    }

    @Test
    void 通过_指针CAS失败拒绝文案() {
        stubHandleBase();
        when(freeFlowRepository.finishTask(eq(10L), eq("approved"), any(), any())).thenReturn(true);
        when(freeFlowRepository.getNextPendingTask(1L, 1)).thenReturn(pendingTask(11L, 1L, 2, "U2"));
        when(freeFlowRepository.casAdvanceInstance(any(), any(), any(), any(), any(), any()))
                .thenReturn(false);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.handle(10L, "approved", null, null, null));
        assertEquals("流程已被他人推进，请刷新后重试", e.getMessage());
    }

    @Test
    void 拒绝_实例终态cancel() {
        stubHandleBase();
        when(freeFlowRepository.finishTask(eq(10L), eq("rejected"), eq("不同意"), any())).thenReturn(true);
        when(freeFlowRepository.casAdvanceInstance(eq(1L), eq(10L), isNull(), isNull(), eq("cancel"), any()))
                .thenReturn(true);

        Map<String, Object> result = service.handle(10L, "rejected", "不同意", null, null);

        assertEquals("cancel", result.get("status"));
        assertEquals("", result.get("currentTaskId"));
    }

    @Test
    void 转交_注入新棒续接水位线并指向第一人() {
        stubHandleBase();
        stubSaveTasks(201L);
        when(freeFlowRepository.finishTask(eq(10L), eq("transferred"), eq("转交"), any())).thenReturn(true);
        // 水位线随全部注入棒次推进：inst.seq=2 + 2 人 = 4
        when(freeFlowRepository.casAdvanceInstance(eq(1L), eq(10L), eq(201L), eq(4), isNull(), isNull()))
                .thenReturn(true);

        Map<String, Object> result = service.handle(10L, "transferred", "转交",
                List.of(" u2 ", "u2", "u3"), List.of("c9", "c9", " "));

        assertEquals("open", result.get("status"));
        assertEquals("201", result.get("currentTaskId"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<FreeFlowTask>> tasks = ArgumentCaptor.forClass(List.class);
        verify(freeFlowRepository).saveTasks(tasks.capture());
        assertEquals(2, tasks.getValue().size());
        // inst.seq=2 → 新棒从 3 续接
        assertEquals(3, tasks.getValue().get(0).getSeq());
        assertEquals("u2", tasks.getValue().get(0).getHandlerId());
        assertEquals("pending", tasks.getValue().get(0).getAction());
        assertEquals(0, tasks.getValue().get(0).getReadFlag());
        assertEquals(4, tasks.getValue().get(1).getSeq());
        assertEquals("u3", tasks.getValue().get(1).getHandlerId());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<FreeFlowCc>> ccs = ArgumentCaptor.forClass(List.class);
        verify(freeFlowRepository).saveCcs(ccs.capture());
        assertEquals(1, ccs.getValue().size());
        assertEquals(1L, ccs.getValue().get(0).getInstId());
        assertNull(ccs.getValue().get(0).getTaskId());
        assertEquals("c9", ccs.getValue().get(0).getUserId());
        assertEquals(0, ccs.getValue().get(0).getReadFlag());
        assertEquals(0, ccs.getValue().get(0).getDelFlag());
    }

    @Test
    void 转交_无接棒人拒绝且不finishTask() {
        stubHandleBase();
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.handle(10L, "transferred", null, List.of(" "), null));
        assertEquals("转交必须指定接棒人", e.getMessage());
        verify(freeFlowRepository, never()).finishTask(any(), anyString(), any(), any());
    }

    @Test
    void 转交_指针CAS失败拒绝文案() {
        stubHandleBase();
        stubSaveTasks(201L);
        when(freeFlowRepository.finishTask(eq(10L), eq("transferred"), any(), any())).thenReturn(true);
        when(freeFlowRepository.casAdvanceInstance(any(), any(), any(), any(), any(), any()))
                .thenReturn(false);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.handle(10L, "transferred", null, List.of("u2"), null));
        assertEquals("流程已被他人推进，请刷新后重试", e.getMessage());
        verify(freeFlowRepository, never()).saveCcs(anyList());
    }

    @Test
    void 退回_接班人恒为发起人且忽略入参收件人() {
        when(freeFlowRepository.getTask(10L)).thenReturn(pendingTask(10L, 1L, 1, "U1"));
        when(freeFlowRepository.getInst(1L)).thenReturn(openInst(1L, "U9", 10L, 2));
        stubSaveTasks(201L);
        when(freeFlowRepository.finishTask(eq(10L), eq("returned"), any(), any())).thenReturn(true);
        when(freeFlowRepository.casAdvanceInstance(eq(1L), eq(10L), eq(201L), eq(3), isNull(), isNull()))
                .thenReturn(true);

        Map<String, Object> result = service.handle(10L, "returned", "退回", List.of("zz"), null);

        assertEquals("open", result.get("status"));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<FreeFlowTask>> tasks = ArgumentCaptor.forClass(List.class);
        verify(freeFlowRepository).saveTasks(tasks.capture());
        assertEquals(1, tasks.getValue().size());
        assertEquals("U9", tasks.getValue().get(0).getHandlerId());
        assertEquals(3, tasks.getValue().get(0).getSeq());
        verify(freeFlowRepository, never()).saveCcs(anyList());
    }

    // ==================== todo：待办 ====================

    @Test
    void 待办任务_实例缺失时展示字段落空串() {
        FreeFlowTask t = pendingTask(10L, 1L, 2, "U1");
        // M4 avue 批端口纯化：pageMyTasks 返回 PageResult，rows/total 口径与原 IPage 一致
        when(freeFlowRepository.pageMyTasks("U1", 1, 10))
                .thenReturn(org.flowengine.domain.model.common.PageResult.of(List.of(t), 1L, 1, 10));
        when(freeFlowRepository.getInstByIds(List.of(1L))).thenReturn(List.of());

        Map<String, Object> result = service.todo("task", 1, 10);

        assertEquals(1L, result.get("total"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> records = (List<Map<String, Object>>) result.get("records");
        Map<String, Object> row = records.get(0);
        assertEquals("10", row.get("id"));
        assertEquals("1", row.get("instId"));
        assertEquals(2, row.get("seq"));
        assertEquals("", row.get("title"));
        assertEquals("", row.get("bizId"));
        assertEquals("", row.get("bizTable"));
        assertEquals("", row.get("configId"));
        assertEquals("", row.get("status"));
        assertEquals("", row.get("createTime"));
    }

    @Test
    void 待办抄送_空值缺省与实例信息回填() {
        FreeFlowCc cc = new FreeFlowCc().setId(5L).setInstId(1L);
        when(freeFlowRepository.pageMyCc("U1", 1, 10))
                .thenReturn(org.flowengine.domain.model.common.PageResult.of(List.of(cc), 1L, 1, 10));
        FreeFlowInst inst = openInst(1L, "U9", 10L, 2).setTitle("标题")
                .setBizId("b").setBizTable("bt").setConfigId(7L).setStarterName("李四");
        when(freeFlowRepository.getInstByIds(List.of(1L))).thenReturn(List.of(inst));

        Map<String, Object> result = service.todo("cc", 1, 10);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> records = (List<Map<String, Object>>) result.get("records");
        Map<String, Object> row = records.get(0);
        assertEquals("5", row.get("id"));
        assertEquals("1", row.get("instId"));
        assertEquals("标题", row.get("title"));
        assertEquals("b", row.get("bizId"));
        assertEquals("bt", row.get("bizTable"));
        assertEquals("7", row.get("configId"));
        assertEquals("李四", row.get("starterName"));
        assertEquals(0, row.get("readFlag"));
        assertEquals("", row.get("createTime"));
    }

    // ==================== trace：轨迹 ====================

    @Test
    void 轨迹_实例不存在拒绝() {
        when(freeFlowRepository.getInst(1L)).thenReturn(null);
        assertEquals("流程不存在", assertThrows(ServiceException.class,
                () -> service.trace(1L)).getMessage());
    }

    @Test
    void 轨迹_非发起人且非参与人拒绝() {
        when(freeFlowRepository.getInst(1L)).thenReturn(openInst(1L, "U9", 10L, 2));
        when(freeFlowRepository.isParticipant(1L, "U1")).thenReturn(false);
        assertEquals("无权查看该流程轨迹", assertThrows(ServiceException.class,
                () -> service.trace(1L)).getMessage());
    }

    @Test
    void 轨迹_发起人可见且字段映射与空值缺省() {
        when(freeFlowRepository.getInst(1L)).thenReturn(openInst(1L, "U1", 10L, 2));
        FreeFlowTask t = pendingTask(10L, 1L, 1, "U1").setAction("approved").setOpinion("同意");
        when(freeFlowRepository.listTasksByInst(1L)).thenReturn(List.of(t));
        when(freeFlowRepository.resolveNames(any())).thenReturn(Map.of("U1", "张三"));

        List<Map<String, Object>> result = service.trace(1L);

        Map<String, Object> row = result.get(0);
        assertEquals("10", row.get("id"));
        assertEquals(1, row.get("seq"));
        assertEquals("U1", row.get("handlerId"));
        assertEquals("张三", row.get("handlerName"));
        assertEquals("approved", row.get("action"));
        assertEquals("同意", row.get("opinion"));
        assertEquals(0, row.get("readFlag"));
        assertEquals("", row.get("createTime"));
        assertEquals("", row.get("finishTime"));
        // 发起人无需参与人判定
        verify(freeFlowRepository, never()).isParticipant(any(), anyString());
    }

    @Test
    void 轨迹_参与人可见且未解析名字落空串() {
        when(freeFlowRepository.getInst(1L)).thenReturn(openInst(1L, "U9", 10L, 2));
        when(freeFlowRepository.isParticipant(1L, "U1")).thenReturn(true);
        FreeFlowTask t = pendingTask(10L, 1L, 1, "U2");
        when(freeFlowRepository.listTasksByInst(1L)).thenReturn(List.of(t));
        when(freeFlowRepository.resolveNames(any())).thenReturn(Map.of());

        List<Map<String, Object>> result = service.trace(1L);

        assertEquals("", result.get(0).get("handlerName"));
    }

    // ==================== urge：发起人短路 ====================

    @Test
    void 催办_发起人无需参与人判定且次数null落0() {
        when(freeFlowRepository.getTask(10L)).thenReturn(pendingTask(10L, 1L, 1, "U2"));
        when(freeFlowRepository.getInst(1L)).thenReturn(openInst(1L, "U1", 10L, 2));
        when(freeFlowRepository.urgeTask(eq(10L), any())).thenReturn(true);

        Map<String, Object> result = service.urge(10L);

        assertEquals("10", result.get("taskId"));
        assertEquals(0, result.get("urgeCount"));
        assertTrue(result.get("urgeTime") instanceof String);
        verify(freeFlowRepository, never()).isParticipant(any(), anyString());
    }
}