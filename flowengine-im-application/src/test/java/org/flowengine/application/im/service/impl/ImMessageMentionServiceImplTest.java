package org.flowengine.application.im.service.impl;

import org.flowengine.application.im.service.ImGroupApplicationService;
import org.flowengine.im.domain.model.aggregate.ImMessage;
import org.flowengine.im.infrastructure.mapper.ImMessageMentionMapper;
import org.flowengine.im.infrastructure.mapper.ImSessionMapper;
import org.flowengine.im.infrastructure.persistence.po.ImMessageMentionPO;
import org.flowengine.im.infrastructure.persistence.po.ImSessionPO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261106-chenweihua：@提及服务的设计口径单测（D4/D5/D6/D7 + 消息删除后的提及收口）。
 *
 * @author chenweihua
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ImMessageMentionServiceImplTest {

    private static final String GROUP_ID = "9001";
    private static final String MSG_ID = "7001";
    private static final String OWNER = "1001";
    private static final String MEMBER_B = "1002";
    private static final String MEMBER_C = "1003";
    private static final String OUTSIDER = "9999";

    @Mock
    private ImMessageMentionMapper mentionMapper;
    @Mock
    private ImSessionMapper sessionMapper;
    @Mock
    private ImGroupApplicationService groupApplicationService;

    private ImMessageMentionServiceImpl mentionService;

    @BeforeEach
    void setUp() {
        mentionService = new ImMessageMentionServiceImpl(mentionMapper, sessionMapper, groupApplicationService);
    }

    private ImMessage groupMessage() {
        ImMessage message = new ImMessage();
        message.setMsgId(MSG_ID);
        message.setSessionId(GROUP_ID);
        message.setToUserId(GROUP_ID);
        message.setFromUserId(OWNER);
        message.setType("group");
        return message;
    }

    private ImMessageMentionPO unreadRow(long userId, String sessionId, String groupId) {
        return ImMessageMentionPO.builder()
                .messageId(MSG_ID)
                .sessionId(sessionId)
                .groupId(groupId)
                .userId(userId)
                .isRead("0")
                .build();
    }

    // ========== D6：私聊忽略 @ 字段 ==========

    @Test
    void resolveForSendIgnoresMentionFieldsInPrivateChat() {
        ImMessage message = groupMessage();
        message.setType("friend");

        mentionService.resolveForSend(message, "friend", List.of(MEMBER_B), true, OWNER);

        assertNull(message.getAtUserIds());
        assertFalse(message.isAtAll());
        verifyNoInteractions(groupApplicationService);
    }

    @Test
    void persistMentionsSkipsPrivateChat() {
        ImMessage message = groupMessage();
        message.setAtUserIds(List.of(MEMBER_B));

        mentionService.persistMentions(message, "friend", "张三");

        verify(mentionMapper, never()).batchInsert(anyList());
    }

    // ========== D5：非群成员静默过滤 ==========

    @Test
    void resolveForSendFiltersNonMembersAndKeepsOrder() {
        when(groupApplicationService.resolveMemberIds(GROUP_ID)).thenReturn(List.of(OWNER, MEMBER_B));

        ImMessage message = groupMessage();
        mentionService.resolveForSend(message, "group", List.of(MEMBER_B, OUTSIDER), false, OWNER);

        assertEquals(List.of(MEMBER_B), message.getAtUserIds());
        assertFalse(message.isAtAll());
    }

    @Test
    void resolveForSendDegradesToPlainMessageWhenAllTargetsFilteredOut() {
        when(groupApplicationService.resolveMemberIds(GROUP_ID)).thenReturn(List.of(OWNER));

        ImMessage message = groupMessage();
        mentionService.resolveForSend(message, "group", List.of(OUTSIDER), false, OWNER);

        assertTrue(message.getAtUserIds().isEmpty());
        assertFalse(message.isAtAll());
    }

    // ========== D4：@所有人仅群主/管理员 ==========

    @Test
    void resolveForSendRejectsAtAllWithoutPermission() {
        when(groupApplicationService.resolveMemberIds(GROUP_ID)).thenReturn(List.of(OWNER, MEMBER_B));
        when(groupApplicationService.canMentionAll(GROUP_ID, MEMBER_B)).thenReturn(false);

        ImMessage message = groupMessage();
        message.setFromUserId(MEMBER_B);
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> mentionService.resolveForSend(message, "group", List.of(), true, MEMBER_B));

        assertEquals("仅群主或管理员可@所有人", error.getMessage());
        verify(mentionMapper, never()).batchInsert(anyList());
    }

    @Test
    void resolveForSendAllowsAtAllForGroupOwner() {
        when(groupApplicationService.resolveMemberIds(GROUP_ID)).thenReturn(List.of(OWNER, MEMBER_B));
        when(groupApplicationService.canMentionAll(GROUP_ID, OWNER)).thenReturn(true);

        ImMessage message = groupMessage();
        mentionService.resolveForSend(message, "group", List.of(), true, OWNER);

        assertTrue(message.isAtAll());
    }

    // ========== D7：提及明细落库 ==========

    @Test
    @SuppressWarnings("unchecked")
    void persistMentionsForAllExcludesSenderAndWritesAllType() {
        when(groupApplicationService.resolveMemberIds(GROUP_ID)).thenReturn(List.of(OWNER, MEMBER_B, MEMBER_C));
        when(mentionMapper.batchInsert(anyList())).thenReturn(2);

        ImMessage message = groupMessage();
        message.setAtAll(true);
        mentionService.persistMentions(message, "group", "张三");

        ArgumentCaptor<List<ImMessageMentionPO>> captor = ArgumentCaptor.forClass(List.class);
        verify(mentionMapper).batchInsert(captor.capture());
        List<ImMessageMentionPO> rows = captor.getValue();
        assertEquals(2, rows.size());
        assertTrue(rows.stream().noneMatch(row -> String.valueOf(row.getUserId()).equals(OWNER)));
        assertTrue(rows.stream().allMatch(row -> "ALL".equals(row.getMentionType())));
        assertTrue(rows.stream().allMatch(row -> "0".equals(row.getIsRead())));
        assertTrue(rows.stream().allMatch(row -> MSG_ID.equals(row.getMessageId())));
    }

    @Test
    void persistMentionsSkipsWhenSenderUserIdIsNotNumeric() {
        ImMessage message = groupMessage();
        message.setFromUserId("guest-abc");
        message.setAtUserIds(List.of(MEMBER_B));

        mentionService.persistMentions(message, "group", "张三");

        verify(mentionMapper, never()).batchInsert(anyList());
    }

    // ========== 进入会话清零 ==========

    @Test
    void clearMentionsMarksRowsReadAndResetsGroupSessionBadge() {
        ImSessionPO session = new ImSessionPO();
        session.setId("row-1");
        when(sessionMapper.selectByOwnerAndTargetGroup(OWNER, GROUP_ID)).thenReturn(session);
        when(mentionMapper.markReadBySession(1001L, GROUP_ID)).thenReturn(3);

        mentionService.clearMentions(OWNER, GROUP_ID, GROUP_ID, "group");

        verify(mentionMapper).markReadBySession(1001L, GROUP_ID);
        verify(sessionMapper).resetMentionUnread("row-1");
    }

    @Test
    void clearMentionsIsNoopWhenUserIdIsNotNumeric() {
        mentionService.clearMentions("guest", GROUP_ID, GROUP_ID, "group");

        verify(mentionMapper, never()).markReadBySession(any(), anyString());
        verifyNoInteractions(sessionMapper);
    }

    // ========== 消息删除后的收口（红点不能只加不减） ==========

    @Test
    void removeMessageMentionsRecalculatesBadgeFromRemainingUnreadRows() {
        ImMessageMentionPO targetB = unreadRow(1002L, GROUP_ID, GROUP_ID);
        ImMessageMentionPO targetC = unreadRow(1003L, GROUP_ID, GROUP_ID);
        when(mentionMapper.selectUnreadTargetsOfMessage(MSG_ID)).thenReturn(List.of(targetB, targetC));
        when(mentionMapper.softDeleteByMessage(MSG_ID)).thenReturn(2);
        when(mentionMapper.countUnreadBySession(1002L, GROUP_ID)).thenReturn(0);
        when(mentionMapper.countUnreadBySession(1003L, GROUP_ID)).thenReturn(4);
        ImSessionPO sessionB = new ImSessionPO();
        sessionB.setId("row-b");
        ImSessionPO sessionC = new ImSessionPO();
        sessionC.setId("row-c");
        when(sessionMapper.selectByOwnerAndTargetGroup("1002", GROUP_ID)).thenReturn(sessionB);
        when(sessionMapper.selectByOwnerAndTargetGroup("1003", GROUP_ID)).thenReturn(sessionC);

        int removed = mentionService.removeMessageMentions(MSG_ID);

        assertEquals(2, removed);
        verify(sessionMapper).setMentionUnread("row-b", 0);
        verify(sessionMapper).setMentionUnread("row-c", 4);
    }

    @Test
    void removeMessageMentionsSkipsBlankId() {
        assertEquals(0, mentionService.removeMessageMentions("  "));
        verifyNoInteractions(mentionMapper);
    }

    @Test
    void removeMessageMentionsIgnoresTargetWithoutSessionRow() {
        when(mentionMapper.selectUnreadTargetsOfMessage(MSG_ID))
                .thenReturn(List.of(unreadRow(1002L, null, GROUP_ID)));
        when(mentionMapper.softDeleteByMessage(MSG_ID)).thenReturn(1);

        int removed = mentionService.removeMessageMentions(MSG_ID);

        assertEquals(1, removed);
        verify(sessionMapper, never()).setMentionUnread(anyString(), anyInt());
    }
}
