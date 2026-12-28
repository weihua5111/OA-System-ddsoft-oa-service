package org.flowengine.application.im.service.impl;

import org.flowengine.application.im.port.ImAppfaPushPort;
import org.flowengine.im.domain.model.aggregate.ImGroupMember;
import org.flowengine.im.domain.model.aggregate.ImMessage;
import org.flowengine.im.domain.repository.ImGroupMemberRepository;
import org.flowengine.im.domain.repository.ImMessageRepository;
import org.flowengine.im.domain.repository.ImRealtimePushPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * 撤回权限判定单测（补齐 ImMessageWithdrawServiceImpl 里
 * 「管理员撤回权限」这条 TODO）。
 * <p>
 * 口径：发送者本人可撤回自己的消息；群聊里群主与管理员可代撤回他人消息；
 * 私聊的非发送者、群里的普通成员与非成员都不给权限。
 *
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ImMessageWithdrawPermissionTest {

    private static final String MSG_ID = "7001";
    private static final String GROUP_ID = "9001";
    private static final Long SENDER_ID = 1001L;
    private static final Long OWNER_ID = 2001L;
    private static final Long ADMIN_ID = 2002L;
    private static final Long MEMBER_ID = 2003L;
    private static final Long OUTSIDER_ID = 2004L;
    private static final Long PEER_ID = 3001L;

    @Mock
    private ImMessageRepository messageRepository;
    @Mock
    private ImGroupMemberRepository groupMemberRepository;
    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private ImRealtimePushPort realtimePushService;
    @Mock
    private ObjectProvider<ImAppfaPushPort> appfaPushPortProvider;

    private ImMessageWithdrawServiceImpl withdrawService;

    @BeforeEach
    void setUp() {
        withdrawService = new ImMessageWithdrawServiceImpl(messageRepository, groupMemberRepository,
                stringRedisTemplate, realtimePushService, appfaPushPortProvider);
    }

    private void givenMessage(Integer chatType, Long fromUserId, String groupId) {
        ImMessage message = new ImMessage();
        message.setMsgId(MSG_ID);
        message.setChatType(chatType);
        message.setFromUserId(String.valueOf(fromUserId));
        message.setToUserId(groupId != null ? groupId : String.valueOf(PEER_ID));
        message.setSessionId(groupId != null ? groupId : fromUserId + "_" + PEER_ID);
        when(messageRepository.findById(MSG_ID)).thenReturn(Optional.of(message));
    }

    private void givenGroupRole(Long userId, String role) {
        ImGroupMember member = new ImGroupMember();
        member.setRole(role);
        when(groupMemberRepository.findByGroupIdAndUserId(GROUP_ID, String.valueOf(userId)))
                .thenReturn(Optional.of(member));
    }

    @Test
    void senderCanWithdrawOwnPrivateMessage() {
        givenMessage(0, SENDER_ID, null);
        assertTrue(withdrawService.hasWithdrawPermission(MSG_ID, SENDER_ID));
    }

    @Test
    void privateChatPeerCannotWithdrawSendersMessage() {
        givenMessage(0, SENDER_ID, null);
        assertFalse(withdrawService.hasWithdrawPermission(MSG_ID, PEER_ID));
    }

    @Test
    void groupOwnerCanWithdrawOthersMessage() {
        givenMessage(1, SENDER_ID, GROUP_ID);
        givenGroupRole(OWNER_ID, "owner");
        assertTrue(withdrawService.hasWithdrawPermission(MSG_ID, OWNER_ID));
    }

    @Test
    void groupAdminCanWithdrawOthersMessage() {
        givenMessage(1, SENDER_ID, GROUP_ID);
        givenGroupRole(ADMIN_ID, "admin");
        assertTrue(withdrawService.hasWithdrawPermission(MSG_ID, ADMIN_ID));
    }

    @Test
    void plainGroupMemberCannotWithdrawOthersMessage() {
        givenMessage(1, SENDER_ID, GROUP_ID);
        givenGroupRole(MEMBER_ID, "member");
        assertFalse(withdrawService.hasWithdrawPermission(MSG_ID, MEMBER_ID));
    }

    @Test
    void nonMemberHasNoPermissionEvenWithNumericRoleLikeString() {
        givenMessage(1, SENDER_ID, GROUP_ID);
        when(groupMemberRepository.findByGroupIdAndUserId(GROUP_ID, String.valueOf(OUTSIDER_ID)))
                .thenReturn(Optional.empty());
        assertFalse(withdrawService.hasWithdrawPermission(MSG_ID, OUTSIDER_ID));
    }

    @Test
    void missingMessageOrBlankInputHasNoPermission() {
        when(messageRepository.findById("404")).thenReturn(Optional.empty());
        assertFalse(withdrawService.hasWithdrawPermission("404", SENDER_ID));
        assertFalse(withdrawService.hasWithdrawPermission(" ", SENDER_ID));
        assertFalse(withdrawService.hasWithdrawPermission(MSG_ID, null));
    }

    /**
     * 回归：客户端发送回包前仍持有本地占位 ID(local_&lt;ts&gt;) 时撤回，
     * 主键查不到应兜底按 clientMsgId 解析到真实消息并允许撤回，不能报「消息不存在」。
     */
    @Test
    void withdrawByLocalClientMsgIdResolvesRealMessage() {
        String localId = "local_1798414612648";
        ImMessage message = new ImMessage();
        message.setMsgId(MSG_ID);
        message.setChatType(0);
        message.setFromUserId(String.valueOf(SENDER_ID));
        message.setToUserId(String.valueOf(PEER_ID));
        message.setSessionId(SENDER_ID + "_" + PEER_ID);
        message.setCreateTime(java.time.LocalDateTime.now());
        when(messageRepository.findById(localId)).thenReturn(Optional.empty());
        when(messageRepository.findByClientMsgId(localId)).thenReturn(Optional.of(message));

        assertTrue(withdrawService.canWithdraw(localId, SENDER_ID));
    }
}
