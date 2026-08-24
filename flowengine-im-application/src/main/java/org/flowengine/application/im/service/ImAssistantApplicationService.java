package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.AssistantDTO;

import java.util.List;
import java.util.Map;

/**
 * 小助手应用服务接口（DDD Application 层）
 * 封装小助手相关业务逻辑：获取助手列表、配置、接待人等
 *
 * @author 陈伟华
 */
public interface ImAssistantApplicationService {

    List<AssistantDTO> getAllAssistants();

    AssistantDTO getAssistantById(String assistantId);

    Map<String, Object> buildAssistantConfig(AssistantDTO assistant);

    List<Map<String, Object>> getReceivers(String assistantId, String deptId);

    List<AssistantDTO> getConfigurableAssistants();

    List<Map<String, Object>> getTips(String keyword, String assistantId);

    Map<String, Object> getAutoReply(String keyword, String assistantId);

    List<Map<String, Object>> getQuickReplies(String assistantId);

    void saveQuickReply(String assistantId, String content, String type);

    void deleteQuickReply(String replyId);

    List<Map<String, Object>> getAllAssistantConfigs();

    void transferToHuman(String sessionId, String receiverId, String assistantId, String reason);

    void endConsult(String sessionId, Integer rating);

    void acceptConsult(String sessionId);

    Map<String, Object> getSessionDetail(String sessionId);

    void submitFeedback(String sessionId, Integer rating, String content, Boolean isResolved);

    void saveAssistantSetting(Object setting);
}
