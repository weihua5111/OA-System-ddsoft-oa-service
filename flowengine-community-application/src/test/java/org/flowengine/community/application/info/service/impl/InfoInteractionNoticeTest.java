package org.flowengine.community.application.info.service.impl;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.community.application.info.dto.InfoNoticeVO;
import org.flowengine.community.domain.repository.info.InfoInteractionRepository;
import org.flowengine.community.domain.model.info.aggregate.InfoNotice;
import org.flowengine.community.domain.model.info.aggregate.InfoNoticeRead;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 公告已读口径单测
 * <p>
 * 覆盖两种行的分界：个人消息（target_user_id 有值，已读状态在 info_notice 本行）与
 * 全员公告（target_user_id 为空，一行服务多人，已读状态只能来自 info_notice_read 明细）。
 * 关键约束是「任何人点开全员公告都不许改动 info_notice 那一行」。
 * <p>
 * 双 @Tag 是必须的：根 pom 的 surefire groups 取 ${profiles.active}，而 dev profile 是 activeByDefault，
 * 只标 local 时默认构建会把本类过滤成 0 个用例且不报错。
 *
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class InfoInteractionNoticeTest {
    private static final LocalDateTime CREATED = LocalDateTime.of(2026, 11, 6, 10, 0, 0);

    @Mock
    private InfoInteractionRepository interactionRepository;

    private InfoInteractionServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new InfoInteractionServiceImpl(interactionRepository);
    }

    @Test
    @DisplayName("全员公告按人已读：读过的人看到已读时间与已读标记，个人消息沿用本行状态")
    void listNoticeUsesPerViewerReadState() {
        InfoNotice broadcast = notice(9001L, "");
        InfoNotice personal = notice(9002L, "1001");
        personal.setIsRead("1");
        personal.setReadTime(CREATED.plusHours(1));
        when(interactionRepository.listNotice(anyString(), anyInt())).thenReturn(List.of(broadcast, personal));
        when(interactionRepository.findBroadcastReads(anyList(), anyString()))
            .thenReturn(Map.of(9001L, CREATED.plusMinutes(5)));

        List<InfoNoticeVO> vos = service.listNotice("1001");

        assertEquals(2, vos.size());
        InfoNoticeVO broadcastVo = vos.get(0);
        assertEquals("1", broadcastVo.getIsRead());
        assertEquals("2026-11-06 10:05:00", broadcastVo.getReadTime());
        assertEquals("2026-11-06 10:00:00", broadcastVo.getCreateTime());
        InfoNoticeVO personalVo = vos.get(1);
        assertEquals("1", personalVo.getIsRead());
        assertEquals("2026-11-06 11:00:00", personalVo.getReadTime());
    }

    @Test
    @DisplayName("未读过的全员公告在未读者视角仍是未读，且不污染已读时间")
    void listNoticeKeepsUnreadForOtherUser() {
        InfoNotice broadcast = notice(9001L, "");
        when(interactionRepository.listNotice(anyString(), anyInt())).thenReturn(List.of(broadcast));
        when(interactionRepository.findBroadcastReads(anyList(), anyString())).thenReturn(java.util.Map.of());

        List<InfoNoticeVO> vos = service.listNotice("2002");

        assertEquals("0", vos.get(0).getIsRead());
        assertNull(vos.get(0).getReadTime());
    }

    @Test
    @DisplayName("标记全员公告已读只插明细，绝不改 info_notice 的共享行")
    void markBroadcastReadInsertsDetailOnly() {
        when(interactionRepository.findNoticeById(9001L)).thenReturn(notice(9001L, ""));
        when(interactionRepository.findBroadcastReads(anyList(), anyString())).thenReturn(java.util.Map.of());

        service.markNoticeRead(9001L, "1001");

        ArgumentCaptor<InfoNoticeRead> captor = ArgumentCaptor.forClass(InfoNoticeRead.class);
        verify(interactionRepository).insertNoticeRead(captor.capture());
        assertEquals(9001L, captor.getValue().getNoticeId());
        assertEquals("1001", captor.getValue().getUserId());
        verify(interactionRepository, never()).updateNotice(any(InfoNotice.class));
    }

    @Test
    @DisplayName("重复标记同一条全员公告幂等：不再插第二条明细")
    void markBroadcastReadIsIdempotent() {
        when(interactionRepository.findNoticeById(9001L)).thenReturn(notice(9001L, ""));
        when(interactionRepository.findBroadcastReads(anyList(), anyString())).thenReturn(java.util.Map.of(9001L, CREATED.plusMinutes(5)));

        service.markNoticeRead(9001L, "1001");

        verify(interactionRepository, never()).insertNoticeRead(any(InfoNoticeRead.class));
    }

    @Test
    @DisplayName("个人消息只能由收件人本人标记已读")
    void markOtherUsersPersonalNoticeRejected() {
        when(interactionRepository.findNoticeById(9002L)).thenReturn(notice(9002L, "2002"));

        assertThrows(ServiceException.class, () -> service.markNoticeRead(9002L, "1001"));

        verify(interactionRepository, never()).updateNotice(any(InfoNotice.class));
        verify(interactionRepository, never()).insertNoticeRead(any(InfoNoticeRead.class));
    }

    @Test
    @DisplayName("个人消息本人标记已读写本行，不写全员公告明细表")
    void markPersonalReadUpdatesRow() {
        when(interactionRepository.findNoticeById(9002L)).thenReturn(notice(9002L, "1001"));

        service.markNoticeRead(9002L, "1001");

        ArgumentCaptor<InfoNotice> captor = ArgumentCaptor.forClass(InfoNotice.class);
        verify(interactionRepository).updateNotice(captor.capture());
        assertEquals("1", captor.getValue().getIsRead());
        assertEquals(9002L, captor.getValue().getId());
        verify(interactionRepository, never()).insertNoticeRead(any(InfoNoticeRead.class));
    }

    @Test
    @DisplayName("未读数 = 个人消息未读条数 + 当前用户未读的全员公告条数")
    void unreadCountSumsBothScopes() {
        when(interactionRepository.countUnreadNotice(anyString())).thenReturn(3L);
        when(interactionRepository.countBroadcastUnread("1001")).thenReturn(2L);

        assertEquals(5L, service.unreadNoticeCount("1001"));
    }

    @Test
    @DisplayName("管理端分页：全员公告下发已读人数，个人消息下发已读状态")
    @SuppressWarnings("unchecked")
    void noticePageMapsBothRowKinds() {
        when(interactionRepository.countNoticePage(any())).thenReturn(2L);
        when(interactionRepository.selectNoticePage(any())).thenReturn(List.of(
            broadcastRow(9001L, 7L),
            personalRow(9002L)));

        Map<String, Object> result = service.noticePage("  公告  ", null, " broadcast ", 1, 20);

        List<InfoNoticeVO> list = (List<InfoNoticeVO>) result.get("list");
        assertEquals(2, list.size());
        assertEquals(Integer.valueOf(7), list.get(0).getReadCount());
        assertNull(list.get(0).getIsRead());
        assertEquals("2026-11-06 10:00:00", list.get(0).getCreateTime());
        assertEquals("1", list.get(1).getIsRead());
        assertNull(list.get(1).getReadCount());
        assertEquals("疯狂的狮子Li", list.get(1).getTargetUserName());
        assertEquals(2L, result.get("total"));

        ArgumentCaptor<Map<String, Object>> params = ArgumentCaptor.forClass(Map.class);
        verify(interactionRepository).selectNoticePage(params.capture());
        assertEquals("公告", params.getValue().get("keyword"));
        assertEquals("broadcast", params.getValue().get("scope"));
        assertEquals(20, params.getValue().get("limit"));
    }

    @Test
    @DisplayName("总数为零不再查列表页")
    void noticePageSkipsListWhenEmpty() {
        when(interactionRepository.countNoticePage(any())).thenReturn(0L);

        Map<String, Object> result = service.noticePage(null, null, null, 1, 20);

        assertTrue(((List<?>) result.get("list")).isEmpty());
        verify(interactionRepository, never()).selectNoticePage(any());
    }

    private static InfoNotice notice(Long id, String targetUserId) {
        InfoNotice po = new InfoNotice();
        po.setId(id);
        po.setType("notice");
        po.setTitle("验证公告" + id);
        po.setContent("内容");
        po.setTargetUserId(targetUserId);
        po.setIsRead("0");
        po.setCreateTime(CREATED);
        return po;
    }

    private static InfoNoticeRead read(Long noticeId, String userId, LocalDateTime readTime) {
        InfoNoticeRead po = new InfoNoticeRead();
        po.setId(9100L + noticeId);
        po.setNoticeId(noticeId);
        po.setUserId(userId);
        po.setReadTime(readTime);
        return po;
    }

    private static Map<String, Object> broadcastRow(Long id, Long readCount) {
        Map<String, Object> row = new HashMap<>();
        row.put("id", id);
        row.put("type", "notice");
        row.put("title", "验证公告" + id);
        row.put("content", "内容");
        row.put("target_user_id", "");
        row.put("is_read", "0");
        row.put("create_time", Timestamp.valueOf(CREATED));
        row.put("read_count", readCount);
        return row;
    }

    private static Map<String, Object> personalRow(Long id) {
        Map<String, Object> row = new HashMap<>();
        row.put("id", id);
        row.put("type", "audit");
        row.put("title", "验证公告" + id);
        row.put("content", "内容");
        row.put("target_user_id", "1001");
        row.put("target_user_name", "疯狂的狮子Li");
        row.put("is_read", "1");
        row.put("read_time", Timestamp.valueOf(CREATED.plusHours(2)));
        row.put("create_time", Timestamp.valueOf(CREATED));
        row.put("read_count", 0L);
        return row;
    }
}
