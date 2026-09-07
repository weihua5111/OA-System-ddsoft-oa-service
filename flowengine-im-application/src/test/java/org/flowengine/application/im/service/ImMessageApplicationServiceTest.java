package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.dto.SendMessageCommand;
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
    private ImMessageQueueService messageQueueService;

    @InjectMocks
    private ImMessageApplicationServiceImpl messageApplicationService;

    private SendMessageCommand sendCommand;
    private MessageDTO testMessage;

    @BeforeEach
    void setUp() {
        // 创建发送消息命令
        sendCommand = new SendMessageCommand();
        sendCommand.setFromUserId("user001");
        sendCommand.setToUserId("user002");
        sendCommand.setContent("测试消息");
        sendCommand.setType("single");

        // 创建测试消息
        testMessage = new MessageDTO();
        testMessage.setId("msg001");
        testMessage.setFromUserId("user001");
        testMessage.setToUserId("user002");
        testMessage.setContent("测试消息");
        testMessage.setType("single");
    }

    /**
     * 测试发送消息业务流程
     */
    @Test
    void testSendMessage_Success() {
        // Arrange
        when(messageDispatchService.dispatchMessage(any(SendMessageCommand.class)))
                .thenReturn(testMessage);

        // Act
        MessageDTO result = messageApplicationService.sendMessage(sendCommand);

        // Assert
        assertNotNull(result);
        assertEquals("msg001", result.getId());
        assertEquals("user001", result.getFromUserId());
        assertEquals("user002", result.getToUserId());
        verify(messageDispatchService, times(1)).dispatchMessage(any(SendMessageCommand.class));
    }

    /**
     * 测试获取聊天历史记录
     */
    @Test
    void testGetChatHistory_Success() {
        // Arrange
        when(messageQueueService.getChatHistory("user002", "single", "msg001", 50))
                .thenReturn(Arrays.asList(testMessage));

        // Act
        List<MessageDTO> result = messageApplicationService.getChatHistory(
                "user002", "single", "msg001", 50);

        // Assert
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("msg001", result.get(0).getId());
    }

    /**
     * 测试标记消息为已读
     */
    @Test
    void testMarkAsRead_Success() {
        // Act
        messageApplicationService.markAsRead("user001", "single");

        // Assert
        verify(messageStateService, times(1)).markAsRead("user001", "single");
    }

    /**
     * 测试撤回消息
     */
    @Test
    void testWithdrawMessage_Success() {
        // Act
        messageApplicationService.withdrawMessage("msg001");

        // Assert
        verify(messageStateService, times(1)).withdrawMessage("msg001");
    }

    /**
     * 测试获取未读消息数量
     */
    @Test
    void testGetUnreadCount_Success() {
        // Arrange
        when(messageStateService.getUnreadCount()).thenReturn(5L);

        // Act
        long result = messageApplicationService.getUnreadCount();

        // Assert
        assertEquals(5L, result);
        verify(messageStateService, times(1)).getUnreadCount();
    }

    /**
     * 测试删除消息
     */
    @Test
    void testDeleteMessage_Success() {
        // Act
        messageApplicationService.deleteMessage("msg001");

        // Assert
        verify(messageStateService, times(1)).deleteMessage("msg001");
    }

    /**
     * 测试根据ID获取消息
     */
    @Test
    void testGetMessageById_Success() {
        // Arrange
        when(messageStateService.getMessageById("msg001")).thenReturn(testMessage);

        // Act
        MessageDTO result = messageApplicationService.getMessageById("msg001");

        // Assert
        assertNotNull(result);
        assertEquals("msg001", result.getId());
    }

    /**
     * 测试清空会话消息
     */
    @Test
    void testClearSessionMessages_Success() {
        // Act
        messageApplicationService.clearSessionMessages("session001", "single");

        // Assert
        verify(messageStateService, times(1)).clearSessionMessages("session001", "single");
    }

    /**
     * 测试消息确认回执
     */
    @Test
    void testAckMessage_Success() {
        // Act
        messageApplicationService.ackMessage("msg001", "user001", "delivered");

        // Assert
        verify(messageStateService, times(1)).ackMessage("msg001", "user001", "delivered");
    }

    /**
     * 测试获取消息阅读信息
     */
    @Test
    void testGetMsgReadInfo_Success() {
        // Arrange
        when(messageStateService.getMsgReadInfo("msg001,msg002"))
                .thenReturn(Arrays.asList(Map.of("msgId", "msg001", "readCount", 2)));

        // Act
        List<Map<String, Object>> result = messageApplicationService.getMsgReadInfo("msg001,msg002");

        // Assert
        assertNotNull(result);
        assertEquals(1, result.size());
    }
}