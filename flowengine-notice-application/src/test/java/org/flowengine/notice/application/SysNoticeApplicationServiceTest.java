package org.flowengine.notice.application;

import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.sse.utils.SseMessageUtils;
import org.flowengine.common.websocket.utils.WebSocketUtils;
import org.flowengine.notice.application.service.ImNoticeDispatcher;
import org.flowengine.notice.domain.model.entity.FlowEngineSysNotice;
import org.flowengine.notice.domain.model.entity.SysNoticeModule;
import org.flowengine.notice.domain.model.entity.SysNoticeOptions;
import org.flowengine.notice.domain.repository.sys.SysModuleRepository;
import org.flowengine.notice.domain.repository.sys.SysNoticeChannelRepository;
import org.flowengine.notice.domain.repository.sys.SysNoticeRepository;
import org.flowengine.notice.domain.repository.sys.SysOptionsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261212-chenweihua
 * 站内信应用服务行为锁定测试（重构前先锁当前行为）：
 * 模块新增缺省与重名文案、用户选项覆盖口径、已读补丁、
 * 落库 String.valueOf 缺键语义、WS+SSE 双推顺序（用户决议保留）、IM 投递守卫与标题缺省。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SysNoticeApplicationServiceTest {

    @Mock
    private SysNoticeRepository noticeRepository;
    @Mock
    private SysModuleRepository moduleRepository;
    @Mock
    private SysOptionsRepository optionsRepository;
    @Mock
    private SysNoticeChannelRepository channelRepository;
    @Mock
    private ImNoticeDispatcher imNoticeDispatcher;

    @InjectMocks
    private SysNoticeApplicationService service;

    @BeforeEach
    void setUp() {
        NoticePushTestSupport.ensureInitialized();
        when(channelRepository.findChannelSwitches(anyString())).thenReturn(new HashMap<>());
    }

    private Map<String, Object> fullMsg() {
        Map<String, Object> msg = new HashMap<>();
        msg.put("toUserId", "1001");
        msg.put("content", "内容");
        msg.put("moduleCode", "201");
        msg.put("functionCode", "211");
        msg.put("contentUrl", "/pc");
        msg.put("appContentUrl", "/app");
        msg.put("title", "标题");
        return msg;
    }

    private SysNoticeModule module(String code, String name) {
        SysNoticeModule m = new SysNoticeModule();
        m.setId("id-" + code);
        m.setCode(code);
        m.setName(name);
        m.setType("1");
        m.setSortNo(3);
        m.setStatus("0");
        m.setPackupMode("1");
        m.setDisplayMode("1");
        m.setRing("1");
        m.setOptionType("1");
        return m;
    }

    private SysNoticeOptions option(String code, String status, String packup, String display, String ring) {
        SysNoticeOptions o = new SysNoticeOptions();
        o.setCode(code);
        o.setStatus(status);
        o.setPackupMode(packup);
        o.setDisplayMode(display);
        o.setRing(ring);
        return o;
    }

    // ==================== 模块管理 ====================

    @Test
    void 模块重名时拒绝且文案逐字不变() {
        SysNoticeModule m = module("a", "审批");
        when(moduleRepository.isExists("审批", "a", "1")).thenReturn(true);
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> service.addModule(m, "9001"));
        assertEquals("模块名称或编码已存在", e.getMessage());
        verify(moduleRepository, never()).insert(any());
    }

    @Test
    void 新增模块缺省_32位无横线ID与创建审计() {
        SysNoticeModule m = module("a", "审批");
        when(moduleRepository.isExists(anyString(), anyString(), anyString())).thenReturn(false);
        service.addModule(m, "9001");
        ArgumentCaptor<SysNoticeModule> captor = ArgumentCaptor.forClass(SysNoticeModule.class);
        verify(moduleRepository).insert(captor.capture());
        SysNoticeModule saved = captor.getValue();
        assertNotNull(saved.getId());
        assertEquals(32, saved.getId().length());
        assertTrue(saved.getId().matches("[0-9a-f]{32}"));
        assertEquals("9001", saved.getCreateBy());
        assertEquals("0", saved.getDelFlag());
        assertNotNull(saved.getCreateTime());
        assertEquals("审批", saved.getName());
        assertEquals("a", saved.getCode());
    }

    // ==================== 用户选项覆盖 ====================

    @Test
    void 用户选项覆盖四字段其余沿用模块() {
        SysNoticeModule m = module("a", "审批");
        when(moduleRepository.findList("1")).thenReturn(List.of(m));
        when(optionsRepository.findList("9001", "1"))
                .thenReturn(List.of(option("a", "1", "2", "2", "0")));
        List<SysNoticeModule> result = service.findOptionsList("9001", "1");
        assertEquals(1, result.size());
        SysNoticeModule r = result.get(0);
        assertEquals("1", r.getStatus());
        assertEquals("2", r.getPackupMode());
        assertEquals("2", r.getDisplayMode());
        assertEquals("0", r.getRing());
        assertEquals("id-a", r.getId());
        assertEquals("a", r.getCode());
        assertEquals("审批", r.getName());
        assertEquals("1", r.getType());
        assertEquals(3, r.getSortNo());
        assertEquals("1", r.getOptionType());
    }

    @Test
    void 未覆盖模块原实例返回且顺序保持() {
        SysNoticeModule m1 = module("a", "审批");
        SysNoticeModule m2 = module("b", "日程");
        when(moduleRepository.findList("1")).thenReturn(List.of(m1, m2));
        when(optionsRepository.findList("9001", "1"))
                .thenReturn(List.of(option("b", "1", "2", "2", "0")));
        List<SysNoticeModule> result = service.findOptionsList("9001", "1");
        assertEquals(2, result.size());
        assertSame(m1, result.get(0));
        assertEquals("b", result.get(1).getCode());
        assertEquals("1", result.get(1).getStatus());
    }

    @Test
    void 覆盖副本不携带审计与统计字段() {
        SysNoticeModule m = module("a", "审批");
        m.setCreateBy("admin");
        m.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        m.setDelFlag("0");
        m.setTenantCode("t1");
        m.setCount(9L);
        when(moduleRepository.findList("1")).thenReturn(List.of(m));
        when(optionsRepository.findList("9001", "1"))
                .thenReturn(List.of(option("a", "1", "2", "2", "0")));
        SysNoticeModule r = service.findOptionsList("9001", "1").get(0);
        assertNull(r.getCreateBy());
        assertNull(r.getCreateTime());
        assertNull(r.getDelFlag());
        assertNull(r.getTenantCode());
        assertNull(r.getCount());
    }

    @Test
    void 同码用户选项后者覆盖前者() {
        SysNoticeModule m = module("a", "审批");
        when(moduleRepository.findList("1")).thenReturn(List.of(m));
        when(optionsRepository.findList("9001", "1")).thenReturn(List.of(
                option("a", "0", "1", "1", "1"),
                option("a", "1", "2", "2", "0")));
        SysNoticeModule r = service.findOptionsList("9001", "1").get(0);
        assertEquals("1", r.getStatus());
        assertEquals("2", r.getPackupMode());
    }

    // ==================== 已读 / 未读统计 ====================

    @Test
    void 单条已读只写id与已读标记补丁() {
        service.readNotice(5L);
        ArgumentCaptor<FlowEngineSysNotice> captor = ArgumentCaptor.forClass(FlowEngineSysNotice.class);
        verify(noticeRepository).updateById(captor.capture());
        FlowEngineSysNotice patch = captor.getValue();
        assertEquals(5L, patch.getId());
        assertEquals("1", patch.getReadFlag());
        assertNotNull(patch.getReadDate());
        assertNull(patch.getContent());
        assertNull(patch.getUserId());
        assertNull(patch.getDelFlag());
        assertNull(patch.getUpdateBy());
        assertNull(patch.getUpdateTime());
    }

    @Test
    void 未读总数键序count在前idList在后() {
        when(noticeRepository.countUnread("9001")).thenReturn(2);
        when(noticeRepository.findUnReadIdList("9001")).thenReturn(List.of(1L, 2L));
        Map<String, Object> result = service.findUnReadTotal("9001");
        assertEquals(List.of("count", "idList"), new ArrayList<>(result.keySet()));
        assertEquals(2, result.get("count"));
        assertEquals(List.of(1L, 2L), result.get("idList"));
    }

    // ==================== 发送：落库 ====================

    @Test
    void 发送落库字段与缺省标记() {
        try (MockedStatic<WebSocketUtils> ws = mockStatic(WebSocketUtils.class);
             MockedStatic<SseMessageUtils> sse = mockStatic(SseMessageUtils.class)) {
            service.saveAndSendNotice(fullMsg(), "9001");
        }
        ArgumentCaptor<FlowEngineSysNotice> captor = ArgumentCaptor.forClass(FlowEngineSysNotice.class);
        verify(noticeRepository).insert(captor.capture());
        FlowEngineSysNotice n = captor.getValue();
        assertEquals("9001", n.getUserId());
        assertEquals("1001", n.getToUserId());
        assertEquals("内容", n.getContent());
        assertEquals("201", n.getModuleCode());
        assertEquals("211", n.getFunctionCode());
        assertEquals("0", n.getReadFlag());
        assertEquals("/pc", n.getContentUrl());
        assertEquals("/app", n.getAppContentUrl());
        assertEquals("9001", n.getCreateBy());
        assertEquals("0", n.getDelFlag());
        assertNotNull(n.getCreateTime());
    }

    @Test
    void 缺键按valueOf口径落字符串null() {
        Map<String, Object> msg = new HashMap<>();
        msg.put("toUserId", "1001");
        msg.put("content", "内容");
        try (MockedStatic<WebSocketUtils> ws = mockStatic(WebSocketUtils.class);
             MockedStatic<SseMessageUtils> sse = mockStatic(SseMessageUtils.class)) {
            service.saveAndSendNotice(msg, "9001");
        }
        ArgumentCaptor<FlowEngineSysNotice> captor = ArgumentCaptor.forClass(FlowEngineSysNotice.class);
        verify(noticeRepository).insert(captor.capture());
        FlowEngineSysNotice n = captor.getValue();
        assertEquals("null", n.getModuleCode());
        assertEquals("null", n.getFunctionCode());
        assertEquals("null", n.getContentUrl());
        assertEquals("null", n.getAppContentUrl());
    }

    // ==================== 发送：双推（用户决议保留，前端按 id 去重） ====================

    @Test
    void 双推WS与SSE各一次且先WS后SSE() {
        List<String> calls = new ArrayList<>();
        try (MockedStatic<WebSocketUtils> ws = mockStatic(WebSocketUtils.class);
             MockedStatic<SseMessageUtils> sse = mockStatic(SseMessageUtils.class)) {
            ws.when(() -> WebSocketUtils.sendMessage(anyLong(), anyString()))
                    .thenAnswer(inv -> { calls.add("ws"); return null; });
            sse.when(() -> SseMessageUtils.sendMessage(anyLong(), anyString()))
                    .thenAnswer(inv -> { calls.add("sse"); return null; });
            service.saveAndSendNotice(fullMsg(), "9001");
        }
        assertEquals(List.of("ws", "sse"), calls);
    }

    @Test
    void 推送体type为1且两通道同载荷() {
        List<String> payloads = new ArrayList<>();
        try (MockedStatic<WebSocketUtils> ws = mockStatic(WebSocketUtils.class);
             MockedStatic<SseMessageUtils> sse = mockStatic(SseMessageUtils.class)) {
            ws.when(() -> WebSocketUtils.sendMessage(eq(1001L), anyString()))
                    .thenAnswer(inv -> { payloads.add(inv.getArgument(1)); return null; });
            sse.when(() -> SseMessageUtils.sendMessage(eq(1001L), anyString()))
                    .thenAnswer(inv -> { payloads.add(inv.getArgument(1)); return null; });
            service.saveAndSendNotice(fullMsg(), "9001");
        }
        assertEquals(2, payloads.size());
        assertEquals(payloads.get(0), payloads.get(1));
        Map<String, Object> pushMsg = JsonUtils.parseMap(payloads.get(0));
        assertEquals("1", pushMsg.get("type"));
        @SuppressWarnings("unchecked")
        Map<String, Object> message = (Map<String, Object>) pushMsg.get("message");
        assertEquals("1001", message.get("toUserId"));
        assertEquals("内容", message.get("content"));
    }

    @Test
    void 接收人为空串时落库但不推送() {
        Map<String, Object> msg = fullMsg();
        msg.put("toUserId", "");
        try (MockedStatic<WebSocketUtils> ws = mockStatic(WebSocketUtils.class);
             MockedStatic<SseMessageUtils> sse = mockStatic(SseMessageUtils.class)) {
            service.saveAndSendNotice(msg, "9001");
            ws.verify(() -> WebSocketUtils.sendMessage(anyLong(), anyString()), never());
            sse.verify(() -> SseMessageUtils.sendMessage(anyLong(), anyString()), never());
        }
        verify(noticeRepository).insert(any());
        verify(imNoticeDispatcher, never()).dispatch(anyString(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void 接收人缺键落null串且不推送不投IM() {
        Map<String, Object> msg = fullMsg();
        msg.remove("toUserId");
        try (MockedStatic<WebSocketUtils> ws = mockStatic(WebSocketUtils.class);
             MockedStatic<SseMessageUtils> sse = mockStatic(SseMessageUtils.class)) {
            service.saveAndSendNotice(msg, "9001");
            ws.verify(() -> WebSocketUtils.sendMessage(anyLong(), anyString()), never());
            sse.verify(() -> SseMessageUtils.sendMessage(anyLong(), anyString()), never());
        }
        ArgumentCaptor<FlowEngineSysNotice> captor = ArgumentCaptor.forClass(FlowEngineSysNotice.class);
        verify(noticeRepository).insert(captor.capture());
        assertEquals("null", captor.getValue().getToUserId());
        verify(imNoticeDispatcher, never()).dispatch(anyString(), anyString(), anyString(), anyString(), anyString());
    }

    // ==================== 发送：IM 同步投递 ====================

    @Test
    void IM渠道关闭时不投IM() {
        when(channelRepository.findChannelSwitches("1001")).thenReturn(Map.of("im", false));
        try (MockedStatic<WebSocketUtils> ws = mockStatic(WebSocketUtils.class);
             MockedStatic<SseMessageUtils> sse = mockStatic(SseMessageUtils.class)) {
            service.saveAndSendNotice(fullMsg(), "9001");
        }
        verify(noticeRepository).insert(any());
        verify(imNoticeDispatcher, never()).dispatch(anyString(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void IM标题缺省系统通知() {
        Map<String, Object> msg = fullMsg();
        msg.remove("title");
        try (MockedStatic<WebSocketUtils> ws = mockStatic(WebSocketUtils.class);
             MockedStatic<SseMessageUtils> sse = mockStatic(SseMessageUtils.class)) {
            service.saveAndSendNotice(msg, "9001");
        }
        verify(imNoticeDispatcher).dispatch("系统通知", "内容", "/pc", "1001", "9001");
    }

    @Test
    void IM标题显式传入原样透传() {
        try (MockedStatic<WebSocketUtils> ws = mockStatic(WebSocketUtils.class);
             MockedStatic<SseMessageUtils> sse = mockStatic(SseMessageUtils.class)) {
            service.saveAndSendNotice(fullMsg(), "9001");
        }
        verify(imNoticeDispatcher).dispatch("标题", "内容", "/pc", "1001", "9001");
    }

    @Test
    void IM投递异常不影响落库() {
        doThrow(new RuntimeException("im down")).when(imNoticeDispatcher)
                .dispatch(anyString(), anyString(), anyString(), anyString(), anyString());
        try (MockedStatic<WebSocketUtils> ws = mockStatic(WebSocketUtils.class);
             MockedStatic<SseMessageUtils> sse = mockStatic(SseMessageUtils.class)) {
            service.saveAndSendNotice(fullMsg(), "9001");
        }
        verify(noticeRepository).insert(any());
    }

    @Test
    void sendImNotice接收人空白跳过() {
        service.sendImNotice("标题", "内容", "/pc", " ", "9001");
        service.sendImNotice("标题", "内容", "/pc", null, "9001");
        verify(imNoticeDispatcher, never()).dispatch(anyString(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void sendImNotice渠道关闭跳过() {
        when(channelRepository.findChannelSwitches("1001")).thenReturn(Map.of("im", false));
        service.sendImNotice("标题", "内容", "/pc", "1001", "9001");
        verify(imNoticeDispatcher, never()).dispatch(anyString(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void sendImNotice正常投递且异常吞掉() {
        service.sendImNotice("标题", "内容", "/pc", "1001", "9001");
        verify(imNoticeDispatcher).dispatch("标题", "内容", "/pc", "1001", "9001");
        doThrow(new RuntimeException("im down")).when(imNoticeDispatcher)
                .dispatch(anyString(), anyString(), anyString(), anyString(), anyString());
        service.sendImNotice("标题", "内容", "/pc", "1001", "9001");
    }
}