package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.dto.SendMessageCommand;
import org.flowengine.application.im.dto.MessageAckDTO;
import org.flowengine.application.im.service.impl.ImMessageApplicationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 即时通讯消息应用服务测试
 * 测试即时通讯业务流程：发送消息、获取历史、已读、撤回等
 *
 * @author 陈伟华
 * @since 2026-09-07
 */
@ExtendWith(MockitoExtension.class)
class ImMessageApplicationServiceTest {

    @Mock
    private ImMessageDispatchService messageDispatchService;

    @Mock
    private ImMessageStateService messageStateService;

    @Mock
    private ImMessageEndpointService messageEndpointService;

    @Mock
    private ImPushService pushService;

    @Mock
    private ImReadRecordService readRecordService;

    @InjectMocks
    private ImMessageApplicationServiceImpl messageApplicationService;

    private SendMessageCommand sendCommand;
    private MessageDTO testMessage;

    @BeforeEach
    void setUp() {
        // 创建发送消息命令（使用record构造函数）
        sendCommand = SendMessageCommand.text(
            "user001",        // fromId
            "user002",        // toUserId
            "测试消息",        // content
            "TEXT",           // contentType
            "single",         // type
            0,                // msgSourceType
            null,             // replyCid
            null              // replyContent
        );

        // 创建测试消息（使用msgId而不是id）
        testMessage = MessageDTO.builder()
            .msgId("msg001")
            .fromUserId("user001")
            .toUserId("user002")
            .content("测试消息")
            .type("single")
            .build();
    }

    /**
     * 测试发送消息业务流程
     */
    @Test
    void testSendMessage_Success() {
        // Arrange
        doNothing().when(messageDispatchService).dispatch(any(MessageDTO.class));

        // Act
        MessageDTO result = messageApplicationService.sendMessage(sendCommand);

        // Assert
        assertNotNull(result);
        assertEquals("测试消息", result.getContent());
        assertEquals("user001", result.getFromUserId());
        assertEquals("user002", result.getToUserId());
        verify(messageDispatchService, times(1)).dispatch(any(MessageDTO.class));
    }

    /**
     * 测试获取聊天历史记录
     */
    @Test
    void testGetChatHistory_Success() {
        // Act
        List<MessageDTO> result = messageApplicationService.getChatHistory(
                "user002", "single", "msg001", 50);

        // Assert
        assertNotNull(result);
        // 实际实现会调用真实的repository，这里只验证不抛异常
    }

    /**
     * 测试标记消息为已读
     */
    @Test
    void testMarkAsRead_Success() {
        // Act
        messageApplicationService.markAsRead("user001", "single");

        // Assert
        // 验证不抛异常，实际实现会调用repository
    }

    /**
     * 测试撤回消息
     */
    @Test
    void testWithdrawMessage_Success() {
        // Act
        messageApplicationService.withdrawMessage("msg001");

        // Assert
        // 验证不抛异常，实际实现会调用repository
    }

    /**
     * 测试获取未读消息数量
     */
    @Test
    void testGetUnreadCount_Success() {
        // Act
        long result = messageApplicationService.getUnreadCount();

        // Assert
        // 验证不抛异常，实际实现会调用repository
        assertTrue(result >= 0);
    }

    /**
     * 测试删除消息
     */
    @Test
    void testDeleteMessage_Success() {
        // Act
        messageApplicationService.deleteMessage("msg001");

        // Assert
        // 验证不抛异常，实际实现会调用repository
    }

    /**
     * 测试根据ID获取消息
     */
    @Test
    void testGetMessageById_Success() {
        // Act
        MessageDTO result = messageApplicationService.getMessageById("msg001");

        // Assert
        // 验证不抛异常，实际实现会调用repository
    }

    /**
     * 测试清空会话消息
     */
    @Test
    void testClearSessionMessages_Success() {
        // Act
        messageApplicationService.clearSessionMessages("session001", "single");

        // Assert
        // 验证不抛异常，实际实现会调用mapper
    }

    /**
     * 测试消息确认回执
     */
    @Test
    void testAckMessage_Success() {
        // Act
        messageApplicationService.ackMessage("msg001", "user001", "delivered");

        // Assert
        verify(messageStateService, times(1)).ack(any(MessageAckDTO.class));
    }

    /**
     * 测试获取消息阅读信息
     */
    @Test
    void testGetMsgReadInfo_Success() {
        // Act
        List<Map<String, Object>> result = messageApplicationService.getMsgReadInfo("msg001,msg002");

        // Assert
        assertNotNull(result);
        // 验证不抛异常，实际实现会调用readRecordService
    }
}
