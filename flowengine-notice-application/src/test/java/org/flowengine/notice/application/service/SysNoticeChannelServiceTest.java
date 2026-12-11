package org.flowengine.notice.application.service;

import org.flowengine.notice.application.SysNoticeApplicationService;
import org.flowengine.notice.domain.repository.sys.SysNoticeChannelRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261212-chenweihua
 * 渠道分发服务行为锁定测试（重构前先锁当前行为）：
 * 未配置默认开启、msg/im 开关组合的发送路径、站内信消息体键齐全（appContentUrl 空串防 "null"）、
 * 异常时已发渠道集合为空。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SysNoticeChannelServiceTest {

    @Mock
    private SysNoticeChannelRepository channelRepository;
    @Mock
    private SysNoticeApplicationService noticeApplicationService;

    @InjectMocks
    private SysNoticeChannelService service;

    private void switches(Map<String, Boolean> sw) {
        when(channelRepository.findChannelSwitches("1001")).thenReturn(sw);
    }

    @Test
    void 未配置渠道默认开启() {
        switches(new HashMap<>());
        assertTrue(service.isEnabled("1001", "im"));
        assertTrue(service.isEnabled("1001", "msg"));
        assertTrue(service.isEnabled("1001", "sms"));
    }

    @Test
    void 显式关闭渠道为关() {
        switches(Map.of("im", false));
        assertFalse(service.isEnabled("1001", "im"));
        assertTrue(service.isEnabled("1001", "msg"));
    }

    @Test
    void 显式开启渠道为开() {
        switches(Map.of("msg", true));
        assertTrue(service.isEnabled("1001", "msg"));
    }

    @Test
    void 接收人空白返回空集合零交互() {
        assertTrue(service.send("内容", "/pc", null, "9001", "201", "211", "标题").isEmpty());
        assertTrue(service.send("内容", "/pc", " ", "9001", "201", "211", "标题").isEmpty());
        verifyNoInteractions(channelRepository, noticeApplicationService);
    }

    @Test
    void msg开时走站内信且不单独投IM_已发渠道含im() {
        switches(Map.of("msg", true, "im", true));
        Set<String> sent = service.send("内容", "/pc", "1001", "9001", "201", "211", "标题");
        assertEquals(java.util.List.of("msg", "im"), new ArrayList<>(sent));
        verify(noticeApplicationService).saveAndSendNotice(any(), eq("9001"));
        verify(noticeApplicationService, never()).sendImNotice(anyString(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void 站内信消息体键齐全且appContentUrl为空串() {
        switches(Map.of("msg", true, "im", false));
        service.send("内容", "/pc", "1001", "9001", "201", "211", "标题");
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        verify(noticeApplicationService).saveAndSendNotice(captor.capture(), eq("9001"));
        Map<String, Object> msg = captor.getValue();
        assertEquals("1001", msg.get("toUserId"));
        assertEquals("9001", msg.get("userId"));
        assertEquals("内容", msg.get("content"));
        assertEquals("201", msg.get("moduleCode"));
        assertEquals("211", msg.get("functionCode"));
        assertEquals("/pc", msg.get("contentUrl"));
        assertEquals("", msg.get("appContentUrl"));
        assertEquals("标题", msg.get("title"));
    }

    @Test
    void msg关im开只发IM() {
        switches(Map.of("msg", false, "im", true));
        Set<String> sent = service.send("内容", "/pc", "1001", "9001", "201", "211", "标题");
        assertEquals(Set.of("im"), sent);
        verify(noticeApplicationService).sendImNotice("标题", "内容", "/pc", "1001", "9001");
        verify(noticeApplicationService, never()).saveAndSendNotice(any(), anyString());
    }

    @Test
    void 双关返回空集合() {
        switches(Map.of("msg", false, "im", false));
        Set<String> sent = service.send("内容", "/pc", "1001", "9001", "201", "211", "标题");
        assertTrue(sent.isEmpty());
        verifyNoInteractions(noticeApplicationService);
    }

    @Test
    void 站内信异常时已发渠道为空() {
        switches(Map.of("msg", true, "im", true));
        doThrow(new RuntimeException("db down")).when(noticeApplicationService)
                .saveAndSendNotice(any(), anyString());
        Set<String> sent = service.send("内容", "/pc", "1001", "9001", "201", "211", "标题");
        assertTrue(sent.isEmpty());
    }

    @Test
    void IM异常时已发渠道为空() {
        switches(Map.of("msg", false, "im", true));
        doThrow(new RuntimeException("im down")).when(noticeApplicationService)
                .sendImNotice(anyString(), anyString(), anyString(), anyString(), anyString());
        Set<String> sent = service.send("内容", "/pc", "1001", "9001", "201", "211", "标题");
        assertTrue(sent.isEmpty());
    }

    @Test
    void 未配置默认双开走站内信() {
        switches(new HashMap<>());
        Set<String> sent = service.send("内容", "/pc", "1001", "9001", "201", "211", "标题");
        assertEquals(Set.of("msg", "im"), sent);
        verify(noticeApplicationService).saveAndSendNotice(any(), eq("9001"));
    }
}