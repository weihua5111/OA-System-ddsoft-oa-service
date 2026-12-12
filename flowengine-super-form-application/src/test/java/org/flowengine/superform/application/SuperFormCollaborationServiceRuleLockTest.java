package org.flowengine.superform.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.notice.application.service.SysNoticeChannelService;
import org.flowengine.superform.domain.model.entity.SuperFormComment;
import org.flowengine.superform.domain.model.entity.SuperFormConfig;
import org.flowengine.superform.domain.model.entity.SuperFormInstance;
import org.flowengine.superform.domain.model.entity.SuperFormInstanceLog;
import org.flowengine.superform.domain.model.entity.SuperFormInstanceShare;
import org.flowengine.superform.domain.repository.SuperFormCommentRepository;
import org.flowengine.superform.domain.repository.SuperFormConfigRepository;
import org.flowengine.superform.domain.repository.SuperFormInstanceLogRepository;
import org.flowengine.superform.domain.repository.SuperFormInstanceRepository;
import org.flowengine.superform.domain.repository.SuperFormInstanceShareRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

/**
 * 超级表单协作服务行为锁定（重构前基线）。
 * <p>
 * 意图：权限语义敏感——先把 permissions 八键口径、五个写守卫的判定条件与文案、
 * 成员补丁（空白不改/null 不改）、分享去重与通知只发新增、评论守卫顺序、
 * 日志显示名映射钉死，再收纯规则进实体。只 Mock 仓储/登录上下文/通知渠道。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
@Tag("local")
class SuperFormCollaborationServiceRuleLockTest {

    @Mock
    private SuperFormInstanceRepository instanceRepository;
    @Mock
    private SuperFormConfigRepository configRepository;
    @Mock
    private SuperFormInstanceShareRepository shareRepository;
    @Mock
    private SuperFormInstanceLogRepository logRepository;
    @Mock
    private SuperFormCommentRepository commentRepository;
    @Mock
    private SysNoticeChannelService noticeChannelService;
    @Mock
    private JdbcTemplate jdbcTemplate;
    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private SuperFormCollaborationService service;

    private MockedStatic<LoginHelper> loginHelper;

    @BeforeEach
    void mockLogin() {
        loginHelper = mockStatic(LoginHelper.class, withSettings().lenient());
        loginHelper.when(LoginHelper::getUserIdStr).thenReturn("U1");
        loginHelper.when(LoginHelper::getNickName).thenReturn("张三");
        loginHelper.when(LoginHelper::getUsername).thenReturn("zhangsan");
    }

    @AfterEach
    void closeLogin() {
        loginHelper.close();
    }

    /** 创建人 U1、负责人 U2、协作人 U3/U4 的实例 */
    private SuperFormInstance instance(Long id) {
        SuperFormInstance instance = new SuperFormInstance().setId(id).setConfigId(1L)
                .setBizKey("superform:" + id).setTitle("采购实例")
                .setCreateBy("U1").setOwnerId("U2").setCollaboratorIds("U3, U4");
        when(instanceRepository.selectById(id)).thenReturn(instance);
        return instance;
    }

    private void loginAs(String userId) {
        loginHelper.when(LoginHelper::getUserIdStr).thenReturn(userId);
    }

    // ==================== permissions ====================

    @Test
    void 权限_创建人可编辑可分享可评论() {
        SuperFormInstance instance = instance(5L);
        Map<String, Object> p = service.permissions(instance);
        assertEquals(true, p.get("isCreator"));
        assertEquals(false, p.get("isOwner"));
        assertEquals(false, p.get("isCollaborator"));
        assertEquals(false, p.get("isSharedTo"));
        assertEquals(true, p.get("canEdit"));
        assertEquals(true, p.get("canComment"));
        assertEquals(true, p.get("canShare"));
        assertEquals(false, p.get("onlyOwnData"));
        assertEquals(List.of("isCreator", "isOwner", "isCollaborator", "isSharedTo",
                "canEdit", "canComment", "canShare", "onlyOwnData"), new ArrayList<>(p.keySet()));
    }

    @Test
    void 权限_负责人与创建人同权() {
        loginAs("U2");
        Map<String, Object> p = service.permissions(instance(5L));
        assertEquals(false, p.get("isCreator"));
        assertEquals(true, p.get("isOwner"));
        assertEquals(true, p.get("canEdit"));
        assertEquals(false, p.get("onlyOwnData"));
    }

    @Test
    void 权限_协作人只可评论且只看自己的数据() {
        loginAs("U3");
        Map<String, Object> p = service.permissions(instance(5L));
        assertEquals(true, p.get("isCollaborator"));
        assertEquals(false, p.get("canEdit"));
        assertEquals(true, p.get("canComment"));
        assertEquals(false, p.get("canShare"));
        assertEquals(true, p.get("onlyOwnData"));
    }

    @Test
    void 权限_被分享人只读() {
        loginAs("U8");
        when(shareRepository.selectByInstanceAndUser(5L, "U8"))
                .thenReturn(new SuperFormInstanceShare().setUserId("U8"));
        Map<String, Object> p = service.permissions(instance(5L));
        assertEquals(true, p.get("isSharedTo"));
        assertEquals(false, p.get("canEdit"));
        assertEquals(false, p.get("canComment"));
        assertEquals(false, p.get("canShare"));
        assertEquals(false, p.get("onlyOwnData"));
    }

    @Test
    void 权限_陌生人全false() {
        loginAs("U9");
        Map<String, Object> p = service.permissions(instance(5L));
        assertEquals(false, p.get("isCreator"));
        assertEquals(false, p.get("isCollaborator"));
        assertEquals(false, p.get("isSharedTo"));
        assertEquals(false, p.get("canComment"));
    }

    @Test
    void 权限_未登录不查分享表() {
        loginAs(null);
        Map<String, Object> p = service.permissions(instance(5L));
        assertEquals(false, p.get("isCreator"));
        assertEquals(false, p.get("isSharedTo"));
        verify(shareRepository, never()).selectByInstanceAndUser(anyLong(), anyString());
    }

    @Test
    void 权限_未登录且无协作人时NPE为存量语义() {
        loginAs(null);
        SuperFormInstance instance = instance(5L).setCollaboratorIds(" ");
        // Set.of().contains(null) 抛 NPE——存量口径，锁住不修
        assertThrows(NullPointerException.class, () -> service.permissions(instance));
    }

    @Test
    void 协作人集合_去空白去重保序() {
        SuperFormInstance instance = instance(5L).setCollaboratorIds(" U3 , U4 ,, U3 , ");
        assertEquals(new LinkedHashSet<>(List.of("U3", "U4")), service.collaboratorIds(instance));
        assertEquals(Set.of(), service.collaboratorIds(null));
        assertEquals(Set.of(), service.collaboratorIds(instance.setCollaboratorIds(" ")));
    }

    // ==================== 写守卫 ====================

    @Test
    void 编辑守卫_陌生人拒绝文案() {
        loginAs("U9");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.requireEditable(instance(5L)));
        assertEquals("只有创建人或负责人可以编辑主表表单", ex.getMessage());
    }

    @Test
    void 编辑守卫_协作人也拒绝() {
        loginAs("U3");
        assertThrows(ServiceException.class, () -> service.requireEditable(instance(5L)));
    }

    @Test
    void 评论守卫_被分享人拒绝文案() {
        loginAs("U8");
        when(shareRepository.selectByInstanceAndUser(5L, "U8")).thenReturn(new SuperFormInstanceShare());
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.requireCommentable(instance(5L)));
        assertEquals("你没有该超级表单实例的评论权限", ex.getMessage());
    }

    @Test
    void 评论守卫_协作人放行() {
        loginAs("U4");
        assertDoesNotThrow(() -> service.requireCommentable(instance(5L)));
    }

    @Test
    void 管理守卫_负责人放行创建人放行() {
        assertDoesNotThrow(() -> service.requireManageable(instance(5L)));
        loginAs("U2");
        assertDoesNotThrow(() -> service.requireManageable(instance(5L)));
    }

    @Test
    void 管理守卫_协作人拒绝文案() {
        loginAs("U3");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.requireManageable(instance(5L)));
        assertEquals("只有创建人或负责人可以分享或修改协作人", ex.getMessage());
    }

    @Test
    void 行新增守卫_协作人放行被分享人拒绝() {
        loginAs("U3");
        assertDoesNotThrow(() -> service.requireRowCreatable(instance(5L)));
        loginAs("U8");
        when(shareRepository.selectByInstanceAndUser(5L, "U8")).thenReturn(new SuperFormInstanceShare());
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.requireRowCreatable(instance(5L)));
        assertEquals("你没有该超级表单实例的数据操作权限", ex.getMessage());
    }

    @Test
    void 行写守卫_创建人可改任意行() {
        assertDoesNotThrow(() -> service.requireRowWritable(instance(5L), "别人"));
        assertDoesNotThrow(() -> service.requireRowWritable(instance(5L), null));
    }

    @Test
    void 行写守卫_协作人只能改自己的行() {
        loginAs("U3");
        assertDoesNotThrow(() -> service.requireRowWritable(instance(5L), "U3"));
        ServiceException other = assertThrows(ServiceException.class,
                () -> service.requireRowWritable(instance(5L), "U4"));
        assertEquals("协作人只能修改自己创建的数据", other.getMessage());
        ServiceException nullCreator = assertThrows(ServiceException.class,
                () -> service.requireRowWritable(instance(5L), null));
        assertEquals("协作人只能修改自己创建的数据", nullCreator.getMessage());
    }

    @Test
    void 行写守卫_其余角色一律拒绝() {
        loginAs("U9");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.requireRowWritable(instance(5L), "U9"));
        assertEquals("你没有该超级表单实例的数据操作权限", ex.getMessage());
    }

    // ==================== updateMembers ====================

    @Test
    void 调整成员_空白负责人不改_null协作人不改() {
        SuperFormInstance instance = instance(5L);
        service.updateMembers(5L, "  ", null);
        assertEquals("U2", instance.getOwnerId());
        assertEquals("U3, U4", instance.getCollaboratorIds());
        assertEquals("U1", instance.getUpdateBy());
        verify(instanceRepository).updateById(instance);
        verify(logRepository).insert(any());
    }

    @Test
    void 调整成员_负责人trim_协作人去空白去重拼接() {
        SuperFormInstance instance = instance(5L);
        service.updateMembers(5L, " U9 ", Arrays.asList(" U3 ", null, "", "U4", "U3"));
        assertEquals("U9", instance.getOwnerId());
        assertEquals("U3,U4", instance.getCollaboratorIds());
    }

    @Test
    void 调整成员_空协作人列表清空() {
        SuperFormInstance instance = instance(5L);
        service.updateMembers(5L, null, List.of());
        assertEquals("", instance.getCollaboratorIds());
    }

    @Test
    void 调整成员_无管理权限先抛错() {
        loginAs("U3");
        assertThrows(ServiceException.class, () -> service.updateMembers(5L, "U9", List.of()));
        verify(instanceRepository, never()).updateById(any());
    }

    // ==================== share / unshare ====================

    @Test
    void 分享_未选人员抛错() {
        instance(5L);
        assertEquals("请选择要分享的人员",
                assertThrows(ServiceException.class, () -> service.share(5L, null)).getMessage());
        assertEquals("请选择要分享的人员",
                assertThrows(ServiceException.class, () -> service.share(5L, List.of())).getMessage());
    }

    @Test
    void 分享_跳过空白自己与已分享_只通知新增() {
        SuperFormInstance instance = instance(5L);
        when(configRepository.selectById(1L)).thenReturn(new SuperFormConfig().setConfigName("采购申请"));
        when(shareRepository.selectByInstanceAndUser(5L, "U4"))
                .thenReturn(new SuperFormInstanceShare().setUserId("U4"));
        service.share(5L, Arrays.asList(" ", "U1", " U4 ", "U8", "U9"));
        ArgumentCaptor<SuperFormInstanceShare> captor = ArgumentCaptor.forClass(SuperFormInstanceShare.class);
        verify(shareRepository, org.mockito.Mockito.times(2)).insert(captor.capture());
        assertEquals(List.of("U8", "U9"), captor.getAllValues().stream().map(SuperFormInstanceShare::getUserId).toList());
        SuperFormInstanceShare first = captor.getAllValues().get(0);
        assertEquals(5L, first.getInstanceId());
        assertEquals("U1", first.getSharedBy());
        assertEquals("0", first.getDelFlag());
        verify(noticeChannelService).send("张三把采购申请分享给你，请查收。",
                "/super-form-instance/detail?id=5", "U8", "U1", "9999", "9999", "采购申请");
        verify(noticeChannelService).send(anyString(), anyString(), eq("U9"), eq("U1"),
                eq("9999"), eq("9999"), eq("采购申请"));
        // 日志 detail 用原始入参拼接（去空白去重，不剔自己/已分享）
        ArgumentCaptor<SuperFormInstanceLog> logCaptor = ArgumentCaptor.forClass(SuperFormInstanceLog.class);
        verify(logRepository, org.mockito.Mockito.atLeastOnce()).insert(logCaptor.capture());
        assertTrue(logCaptor.getAllValues().stream()
                .anyMatch(l -> "share".equals(l.getAction()) && "分享给：U1,U4,U8,U9".equals(l.getDetail())));
    }

    @Test
    void 分享_配置名空白回落实例标题() {
        instance(5L);
        when(configRepository.selectById(1L)).thenReturn(new SuperFormConfig().setConfigName(" "));
        service.share(5L, List.of("U8"));
        verify(noticeChannelService).send(eq("张三把采购实例分享给你，请查收。"), anyString(), eq("U8"),
                eq("U1"), eq("9999"), eq("9999"), eq("采购实例"));
    }

    @Test
    void 分享_全部已分享时不发通知() {
        instance(5L);
        when(shareRepository.selectByInstanceAndUser(5L, "U8")).thenReturn(new SuperFormInstanceShare());
        service.share(5L, List.of("U8"));
        verify(shareRepository, never()).insert(any());
        verifyNoInteractions(noticeChannelService);
    }

    @Test
    void 分享_通知失败留痕且不中断() {
        instance(5L);
        when(configRepository.selectById(1L)).thenReturn(null);
        doThrow(new RuntimeException("IM 挂了")).when(noticeChannelService)
                .send(anyString(), anyString(), anyString(), anyString(), anyString(), anyString(), anyString());
        assertDoesNotThrow(() -> service.share(5L, List.of("U8", "U9")));
        ArgumentCaptor<SuperFormInstanceLog> captor = ArgumentCaptor.forClass(SuperFormInstanceLog.class);
        verify(logRepository, org.mockito.Mockito.atLeastOnce()).insert(captor.capture());
        List<String> failDetails = captor.getAllValues().stream()
                .filter(l -> "share_notice_failed".equals(l.getAction()))
                .map(SuperFormInstanceLog::getDetail).toList();
        assertEquals(List.of("通知发送失败：U8", "通知发送失败：U9"), failDetails);
    }

    @Test
    void 取消分享_未选人员抛错_正常trim() {
        instance(5L);
        assertEquals("请选择要取消分享的人员",
                assertThrows(ServiceException.class, () -> service.unshare(5L, " ")).getMessage());
        service.unshare(5L, " U8 ");
        verify(shareRepository).deleteByInstanceAndUser(5L, "U8");
    }

    @Test
    void 分享列表_姓名缺失回落ID() {
        instance(5L);
        when(shareRepository.selectByInstanceId(5L)).thenReturn(List.of(
                new SuperFormInstanceShare().setUserId("3").setSharedBy("1")));
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());
        List<Map<String, Object>> rows = service.shares(5L);
        assertEquals(1, rows.size());
        assertEquals("3", rows.get(0).get("userId"));
        assertEquals("3", rows.get(0).get("userName"));
        assertEquals("1", rows.get(0).get("sharedByName"));
    }

    // ==================== writeLog / logs ====================

    @Test
    void 写日志_对象类型缺省instance() {
        service.writeLog(5L, "view", null, "5", "标题", null);
        ArgumentCaptor<SuperFormInstanceLog> captor = ArgumentCaptor.forClass(SuperFormInstanceLog.class);
        verify(logRepository).insert(captor.capture());
        assertEquals("instance", captor.getValue().getTargetType());
        assertEquals("U1", captor.getValue().getOperatorId());
        assertEquals("张三", captor.getValue().getOperatorName());
    }

    @Test
    void 写日志_失败吞异常不影响主流程() {
        when(logRepository.insert(any())).thenThrow(new RuntimeException("库挂了"));
        assertDoesNotThrow(() -> service.writeLog(5L, "view", "instance", "5", "标题", null));
    }

    @Test
    void 操作日志_显示名映射与分页钳制() {
        instance(5L);
        when(logRepository.countByInstanceId(5L)).thenReturn(2L);
        SuperFormInstanceLog create = new SuperFormInstanceLog().setId(11L).setAction("create")
                .setTargetType("comment").setOperatorId("3").setOperatorName("旧名");
        SuperFormInstanceLog unknown = new SuperFormInstanceLog().setId(12L).setAction("custom")
                .setTargetType("other");
        when(logRepository.selectPageByInstanceId(0, 20, 5L)).thenReturn(List.of(create, unknown));
        Map<String, Object> row3 = new HashMap<>();
        row3.put("user_id", 3L);
        row3.put("nick_name", "李四");
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(row3));
        Map<String, Object> result = service.logs(5L, null, 0);
        assertEquals(2L, result.get("total"));
        List<Map<String, Object>> rows = (List<Map<String, Object>>) result.get("rows");
        assertEquals("新建", rows.get(0).get("actionName"));
        assertEquals("评论", rows.get(0).get("targetTypeName"));
        assertEquals("李四", rows.get(0).get("operatorName"));
        assertEquals("11", rows.get(0).get("id"));
        assertEquals("custom", rows.get(1).get("actionName"));
        assertEquals("实例", rows.get(1).get("targetTypeName"));
        verify(logRepository).selectPageByInstanceId(0, 20, 5L);
    }

    @Test
    void 操作日志_页码钳制offset() {
        instance(5L);
        when(logRepository.countByInstanceId(5L)).thenReturn(0L);
        when(logRepository.selectPageByInstanceId(200, 200, 5L)).thenReturn(List.of());
        service.logs(5L, 2, 500);
        verify(logRepository).selectPageByInstanceId(200, 200, 5L);
    }

    // ==================== 评论 ====================

    private SuperFormConfig commentConfig() {
        SuperFormConfig config = new SuperFormConfig().setId(1L).setConfigName("采购申请")
                .setCommentEnabled("1");
        when(configRepository.selectById(1L)).thenReturn(config);
        return config;
    }

    @Test
    void 发表评论_守卫顺序_权限先于配置开关先于内容() {
        instance(5L);
        loginAs("U9");
        assertEquals("你没有该超级表单实例的评论权限",
                assertThrows(ServiceException.class,
                        () -> service.createComment(5L, " ", null, null, null, null)).getMessage());
        loginAs("U1");
        commentConfig().setCommentEnabled("0");
        assertEquals("该超级表单配置未开启评论",
                assertThrows(ServiceException.class,
                        () -> service.createComment(5L, " ", null, null, null, null)).getMessage());
        commentConfig().setCommentEnabled("1");
        assertEquals("评论内容不能为空",
                assertThrows(ServiceException.class,
                        () -> service.createComment(5L, " ", null, null, null, null)).getMessage());
    }

    @Test
    void 发表评论_缺省值与trim() {
        instance(5L);
        commentConfig();
        doAnswer(inv -> {
            inv.getArgument(0, SuperFormComment.class).setId(99L);
            return 1;
        }).when(commentRepository).insert(any());
        Map<String, Object> row = service.createComment(5L, " 说两句 ", null, null, null, " ");
        ArgumentCaptor<SuperFormComment> captor = ArgumentCaptor.forClass(SuperFormComment.class);
        verify(commentRepository).insert(captor.capture());
        SuperFormComment saved = captor.getValue();
        assertEquals("说两句", saved.getContent());
        assertEquals("", saved.getMentionIds());
        assertEquals("", saved.getMentionNames());
        assertEquals("", saved.getAttachments());
        assertEquals("", saved.getTag());
        assertEquals("U1", saved.getCreateBy());
        assertEquals("张三", saved.getCreateName());
        assertEquals("0", saved.getDelFlag());
        assertEquals("99", row.get("id"));
        assertEquals("说两句", row.get("content"));
        verify(logRepository).insert(any());
    }

    @Test
    void 发表评论_只传提及ID时按用户表补姓名() {
        instance(5L);
        commentConfig();
        Map<String, Object> user = new HashMap<>();
        user.put("user_id", 3L);
        user.put("nick_name", "李四");
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(user));
        service.createComment(5L, "内容", List.of("3", "4"), null, null, " bug ");
        ArgumentCaptor<SuperFormComment> captor = ArgumentCaptor.forClass(SuperFormComment.class);
        verify(commentRepository).insert(captor.capture());
        assertEquals("3,4", captor.getValue().getMentionIds());
        assertEquals("李四,4", captor.getValue().getMentionNames());
        assertEquals("bug", captor.getValue().getTag());
    }

    @Test
    void 发表评论_附件序列化与脏JSON按空处理() {
        instance(5L);
        commentConfig();
        List<Map<String, Object>> attachments = List.of(Map.of("name", "a.txt"));
        service.createComment(5L, "内容", null, null, attachments, null);
        ArgumentCaptor<SuperFormComment> captor = ArgumentCaptor.forClass(SuperFormComment.class);
        verify(commentRepository).insert(captor.capture());
        assertEquals("[{\"name\":\"a.txt\"}]", captor.getValue().getAttachments());
        // 列表侧：脏 JSON 按空处理；mention 拆分不去重（与协作人集合口径刻意不同）
        SuperFormComment dirty = new SuperFormComment().setId(1L).setContent("x")
                .setMentionIds("3,3,4").setAttachments("{bad json");
        when(commentRepository.selectByInstanceId(5L)).thenReturn(List.of(dirty));
        List<Map<String, Object>> rows = service.comments(5L);
        assertEquals(List.of("3", "3", "4"), rows.get(0).get("mentionIds"));
        assertEquals(List.of(), rows.get(0).get("attachments"));
    }

    @Test
    void 删除评论_不存在或跨实例与只能删自己() {
        instance(5L);
        when(commentRepository.selectById(99L)).thenReturn(null);
        assertEquals("评论不存在或已被删除",
                assertThrows(ServiceException.class, () -> service.deleteComment(5L, 99L)).getMessage());
        when(commentRepository.selectById(99L)).thenReturn(new SuperFormComment().setInstanceId(6L));
        assertEquals("评论不存在或已被删除",
                assertThrows(ServiceException.class, () -> service.deleteComment(5L, 99L)).getMessage());
        when(commentRepository.selectById(99L))
                .thenReturn(new SuperFormComment().setInstanceId(5L).setCreateBy("U2"));
        assertEquals("只能删除自己的评论",
                assertThrows(ServiceException.class, () -> service.deleteComment(5L, 99L)).getMessage());
        when(commentRepository.selectById(99L))
                .thenReturn(new SuperFormComment().setInstanceId(5L).setCreateBy("U1"));
        service.deleteComment(5L, 99L);
        verify(commentRepository).deleteById(99L);
    }

    @Test
    void 实例不存在_各入口统一文案() {
        when(instanceRepository.selectById(5L)).thenReturn(null);
        assertEquals("超级表单实例不存在或已被删除",
                assertThrows(ServiceException.class, () -> service.shares(5L)).getMessage());
        assertEquals("超级表单实例不存在或已被删除",
                assertThrows(ServiceException.class, () -> service.logs(5L, 1, 10)).getMessage());
        assertEquals("超级表单实例不存在或已被删除",
                assertThrows(ServiceException.class, () -> service.comments(5L)).getMessage());
        assertEquals("超级表单实例不存在或已被删除",
                assertThrows(ServiceException.class, () -> service.share(5L, List.of("U8"))).getMessage());
    }
}