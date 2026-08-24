package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.AssistantDTO;
import org.flowengine.application.im.service.ImAssistantApplicationService;
import org.flowengine.im.domain.model.aggregate.ImAssistantSetting;
import org.flowengine.im.domain.repository.ImAssistantRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class ImAssistantApplicationServiceImpl implements ImAssistantApplicationService {

    private final ImAssistantRepository assistantRepository;

    @Override
    public List<AssistantDTO> getAllAssistants() {
        List<ImAssistantSetting> all = assistantRepository.findAll();
        List<AssistantDTO> result = new ArrayList<>();
        for (ImAssistantSetting s : all) {
            result.add(toAssistantDTO(s));
        }
        return result;
    }

    @Override
    public AssistantDTO getAssistantById(String assistantId) {
        ImAssistantSetting setting = assistantRepository.findById(assistantId);
        if (setting == null) {
            return null;
        }
        return toAssistantDTO(setting);
    }

    @Override
    public Map<String, Object> buildAssistantConfig(AssistantDTO assistant) {
        if (assistant == null) return new HashMap<>();
        Map<String, Object> config = new HashMap<>();
        config.put("id", assistant.id());
        config.put("name", assistant.name());
        config.put("logo", assistant.logoImageAddress());
        config.put("robot", assistant.robotImageAddress());
        config.put("backgroundColor", assistant.backgroundColour());
        config.put("leftBubbleColor", assistant.leftBubbleColour());
        config.put("rightBubbleColor", assistant.rightBubbleColour());
        config.put("leftBubbleChars", assistant.leftBubbleCharacters());
        config.put("rightBubbleChars", assistant.rightBubbleCharacters());
        config.put("help", assistant.help());
        config.put("receptionList", assistant.receptionList());
        config.put("selectedApp", assistant.selectedApp());
        config.put("selectedAppName", assistant.selectedAppName());
        return config;
    }

    @Override
    public List<Map<String, Object>> getReceivers(String assistantId, String deptId) {
        return new ArrayList<>();
    }

    @Override
    public List<AssistantDTO> getConfigurableAssistants() {
        List<ImAssistantSetting> open = assistantRepository.findByIsOpen();
        List<AssistantDTO> result = new ArrayList<>();
        for (ImAssistantSetting s : open) {
            result.add(toAssistantDTO(s));
        }
        return result;
    }

    @Override
    public List<Map<String, Object>> getTips(String keyword, String assistantId) {
        return new ArrayList<>();
    }

    @Override
    public Map<String, Object> getAutoReply(String keyword, String assistantId) {
        return new HashMap<>();
    }

    @Override
    public List<Map<String, Object>> getQuickReplies(String assistantId) {
        return new ArrayList<>();
    }

    @Override
    public void saveQuickReply(String assistantId, String content, String type) {
        log.info("[Assistant] 保存快捷回复: assistantId={}", assistantId);
    }

    @Override
    public void deleteQuickReply(String replyId) {
        log.info("[Assistant] 删除快捷回复: replyId={}", replyId);
    }

    @Override
    public List<Map<String, Object>> getAllAssistantConfigs() {
        List<AssistantDTO> all = getAllAssistants();
        List<Map<String, Object>> result = new ArrayList<>();
        for (AssistantDTO a : all) {
            result.add(buildAssistantConfig(a));
        }
        return result;
    }

    @Override
    public void transferToHuman(String sessionId, String receiverId, String assistantId, String reason) {
        log.info("[Assistant] 转人工: sessionId={}, receiverId={}", sessionId, receiverId);
    }

    @Override
    public void endConsult(String sessionId, Integer rating) {
        log.info("[Assistant] 结束咨询: sessionId={}, rating={}", sessionId, rating);
    }

    @Override
    public void acceptConsult(String sessionId) {
        log.info("[Assistant] 接受咨询: sessionId={}", sessionId);
    }

    @Override
    public Map<String, Object> getSessionDetail(String sessionId) {
        return new HashMap<>();
    }

    @Override
    public void submitFeedback(String sessionId, Integer rating, String content, Boolean isResolved) {
        log.info("[Assistant] 提交反馈: sessionId={}, rating={}", sessionId, rating);
    }

    @Override
    public void saveAssistantSetting(Object setting) {
        log.info("[Assistant] 保存助手设置");
    }

    private AssistantDTO toAssistantDTO(ImAssistantSetting s) {
        if (s == null) return null;
        return new AssistantDTO(
            s.getImAssistantSettingId(),
            s.getName(),
            s.getBackgroundImageType(),
            s.getBackgroundImage(),
            s.getBackgroundColour(),
            s.getLeftBubbleColour(),
            s.getLeftBubbleCharacters(),
            s.getRightBubbleColour(),
            s.getRightBubbleCharacters(),
            s.getLogoImageAddress(),
            s.getRobotImageAddress(),
            s.getReceptionList(),
            s.getHelp(),
            s.getSelectedApp(),
            s.getSelectedAppName(),
            s.getOriginMarking(),
            s.getIsOpenColumn(),
            s.getColumnId(),
            null,
            s.getIsHistory(),
            s.getIsNoLogin(),
            s.getVirtuallyUserId(),
            s.getPhoto(),
            s.getCreateBy(),
            s.getCreateTime(),
            s.getDelFlag()
        );
    }
}
