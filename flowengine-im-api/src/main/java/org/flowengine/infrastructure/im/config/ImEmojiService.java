package org.flowengine.infrastructure.im.config;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * IM表情处理服务（遗留 STOMP 推送）
 * <p>
 * 20260912：仅 {@code flowengine.im.legacy-stomp-enabled=true} 时启用。
 * @author 陈伟华
 * @deprecated 表情反应应走 {@code ImRealtimePushService}
 */
@Deprecated
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.im", name = "legacy-stomp-enabled", havingValue = "true")
public class ImEmojiService {
    private static final Logger log = LoggerFactory.getLogger(ImEmojiService.class);

    private final ImSecurityUtil securityUtil;
    private final ImAsyncMessageService asyncMessageService;

    /** 表情动作枚举 */
    public enum EmojiAction {
        THUMBS_UP("thumbs_up", "👍", "点赞"),
        HEART("heart", "❤️", "爱心"),
        LAUGH("laugh", "😂", "大笑"),
        SURPRISE("surprise", "😮", "惊讶"),
        SAD("sad", "😢", "悲伤"),
        ANGRY("angry", "😡", "愤怒");

        private final String code;
        private final String emoji;
        private final String desc;

        EmojiAction(String code, String emoji, String desc) {
            this.code = code;
            this.emoji = emoji;
            this.desc = desc;
        }

        public String getCode() {
            return code;
        }

        public String getEmoji() {
            return emoji;
        }

        public String getDesc() {
            return desc;
        }

        public static EmojiAction fromCode(String code) {
            for (EmojiAction action : values()) {
                if (action.code.equals(code)) {
                    return action;
                }
            }
            return null;
        }
    }

    /** 表情映射表 */
    private static final Map<String, String> EMOJI_PACK = new HashMap<>();

    static {
        // 标准表情映射
        EMOJI_PACK.put("[微笑]", "😊");
        EMOJI_PACK.put("[大笑]", "😂");
        EMOJI_PACK.put("[微笑]", "😊");
        EMOJI_PACK.put("[哭泣]", "😭");
        EMOJI_PACK.put("[惊讶]", "😮");
        EMOJI_PACK.put("[撇嘴]", "😜");
        EMOJI_PACK.put("[色]", "😍");
        EMOJI_PACK.put("[发呆]", "😶");
        EMOJI_PACK.put("[得意]", "😏");
        EMOJI_PACK.put("[流泪]", "😭");
        EMOJI_PACK.put("[害羞]", "😊");
        EMOJI_PACK.put("[闭嘴]", "🤐");
        EMOJI_PACK.put("[睡]", "😴");
        EMOJI_PACK.put("[大哭]", "😭");
        EMOJI_PACK.put("[尴尬]", "😳");
        EMOJI_PACK.put("[发怒]", "😠");
        EMOJI_PACK.put("[调皮]", "😜");
        EMOJI_PACK.put("[呲牙]", "😬");
        EMOJI_PACK.put("[微笑]", "😊");
        EMOJI_PACK.put("[害怕]", "😨");
        EMOJI_PACK.put("[无语]", "😑");
        EMOJI_PACK.put("[bye]", "👋");
        EMOJI_PACK.put("[加油]", "💪");
        EMOJI_PACK.put("[good]", "👍");
        EMOJI_PACK.put("[bad]", "👎");
        EMOJI_PACK.put("[OK]", "👌");
        EMOJI_PACK.put("[NO]", "✋");
    }

    // ==================== 表情解析方法 ====================

    /**
     * 解析消息内容中的表情符号
     *
     * @param content 原始消息内容
     * @return 解析后的消息内容
     */
    public String parseEmoji(String content) {
        if (content == null || content.isEmpty()) {
            return content;
        }

        String result = content;
        for (Map.Entry<String, String> entry : EMOJI_PACK.entrySet()) {
            result = result.replace(entry.getKey(), entry.getValue());
        }
        return result;
    }

    /**
     * 检查消息是否包含表情
     *
     * @param content 消息内容
     * @return 是否包含表情
     */
    public boolean containsEmoji(String content) {
        if (content == null || content.isEmpty()) {
            return false;
        }

        for (String key : EMOJI_PACK.keySet()) {
            if (content.contains(key)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 从消息内容中提取表情
     *
     * @param content 消息内容
     * @return 表情列表
     */
    public java.util.List<String> extractEmojis(String content) {
        java.util.List<String> emojis = new java.util.ArrayList<>();
        if (content == null || content.isEmpty()) {
            return emojis;
        }

        for (Map.Entry<String, String> entry : EMOJI_PACK.entrySet()) {
            if (content.contains(entry.getKey())) {
                emojis.add(entry.getValue());
            }
        }
        return emojis;
    }

    // ==================== 表情反应发送 ====================

    /**
     * 发送表情反应
     *
     * @param userId     发送者用户ID
     * @param msgId       消息ID
     * @param toUserId    接收者ID
     * @param action      表情动作
     * @return 是否发送成功
     */
    public boolean sendEmojiReaction(String userId, String msgId, String toUserId, EmojiAction action) {
        try {
            log.info("[IM-Emoji] 发送表情反应， userId={}, msgId={}, action={}", userId, msgId, action);

            // 构建表情反应消息
            Map<String, Object> reaction = new HashMap<>();
            reaction.put("type", "emoji_reaction");
            reaction.put("msgId", msgId);
            reaction.put("fromUserId", userId);
            reaction.put("toUserId", toUserId);
            reaction.put("emoji", action.emoji);
            reaction.put("action", action.code);
            reaction.put("desc", action.desc);
            reaction.put("timestamp", System.currentTimeMillis());

            // 异步推送消息
            asyncMessageService.pushMessageAsync(toUserId, reaction);

            return true;
        } catch (Exception e) {
            log.error("[IM-Emoji] 发送表情反应失败， userId={}, msgId={}", userId, msgId, e);
            return false;
        }
    }

    /**
     * 批量发送表情反应
     *
     * @param userId    发送者用户ID
     * @param msgIds    消息ID列表
     * @param toUserId  接收者ID
     * @param action    表情动作
     * @return 成功发送数量
     */
    public int batchSendEmojiReaction(String userId, java.util.List<String> msgIds,
                                       String toUserId, EmojiAction action) {
        int successCount = 0;
        for (String msgId : msgIds) {
            if (sendEmojiReaction(userId, msgId, toUserId, action)) {
                successCount++;
            }
        }
        log.info("[IM-Emoji] 批量发送表情反应， userId={}, total={}, success={}",
                userId, msgIds.size(), successCount);
        return successCount;
    }

    // ==================== 表情包管理 ====================

    /**
     * 获取表情包映射
     *
     * @return 表情包映射
     */
    public Map<String, String> getEmojiPack() {
        return new HashMap<>(EMOJI_PACK);
    }

    /**
     * 添加自定义表情
     *
     * @param alias  别名
     * @param emoji  表情符号
     */
    public void addCustomEmoji(String alias, String emoji) {
        EMOJI_PACK.put("[" + alias + "]", emoji);
        log.info("[IM-Emoji] 添加自定义表情， alias={}, emoji={}", alias, emoji);
    }

    /**
     * 移除自定义表情
     *
     * @param alias 别名
     */
    public void removeCustomEmoji(String alias) {
        EMOJI_PACK.remove("[" + alias + "]");
        log.info("[IM-Emoji] 移除自定义表情， alias={}", alias);
    }

    /**
     * 获取所有表情类型
     *
     * @return 表情类型列表
     */
    public java.util.List<Map<String, String>> getAllEmojiTypes() {
        java.util.List<Map<String, String>> types = new java.util.ArrayList<>();
        for (EmojiAction action : EmojiAction.values()) {
            Map<String, String> item = new HashMap<>();
            item.put("code", action.code);
            item.put("emoji", action.emoji);
            item.put("desc", action.desc);
            types.add(item);
        }
        return types;
    }
}
