package org.flowengine.workai.application.support;

import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.WaUsage;
import org.flowengine.workai.domain.service.AiRules;

/**
 * 输出敏感信息脱敏汇：对流式增量保留尾部缓冲区，避免手机号/身份证/银行卡跨分片漏脱敏。
 * 20261228-chenweihua：仅包装 onDelta，其它事件原样透传。
 */
public final class MaskingChatSink implements AiChatSink {

    private static final int TAIL = 48;
    private static final int FORCE_FLUSH = 192;

    private final AiChatSink delegate;
    private final StringBuilder pending = new StringBuilder();

    public MaskingChatSink(AiChatSink delegate) {
        this.delegate = delegate;
    }

    @Override
    public void onDelta(String text) {
        if (text == null || text.isEmpty()) {
            return;
        }
        pending.append(text);
        emit(false);
    }

    /** 结束前把缓冲区剩余文本脱敏后发出 */
    public void flush() {
        emit(true);
    }

    private void emit(boolean force) {
        int len = pending.length();
        if (len == 0) {
            return;
        }
        if (!force && len < TAIL) {
            return;
        }
        int cut = force ? len : len - TAIL;
        if (cut <= 0) {
            return;
        }
        // 尽量在字母数字边界切分，避免把手机号/邮箱/证件号从中间切开
        int safe = cut;
        while (safe > 0 && safe < len && isWordChar(pending.charAt(safe - 1)) && isWordChar(pending.charAt(safe))) {
            safe--;
        }
        if (safe == 0) {
            if (!force && len < FORCE_FLUSH) {
                return;
            }
            safe = cut;
        }
        String chunk = AiRules.maskSensitive(pending.substring(0, safe));
        pending.delete(0, safe);
        if (!chunk.isEmpty()) {
            delegate.onDelta(chunk);
        }
    }

    private static boolean isWordChar(char c) {
        return Character.isLetterOrDigit(c) || c == '@' || c == '.' || c == '_' || c == '-' || c == '+';
    }

    @Override
    public void onReasoning(String text) {
        delegate.onReasoning(text);
    }

    @Override
    public void onUsage(WaUsage usage) {
        delegate.onUsage(usage);
    }

    @Override
    public void onDone(String finishReason) {
        flush();
        delegate.onDone(finishReason);
    }

    @Override
    public boolean cancelled() {
        return delegate.cancelled();
    }

    @Override
    public void onMeta(Map<String, Object> meta) {
        delegate.onMeta(meta);
    }

    @Override
    public void onTool(Map<String, Object> event) {
        delegate.onTool(event);
    }

    @Override
    public void onCitation(List<Map<String, Object>> items) {
        delegate.onCitation(items);
    }

    @Override
    public void onApproval(Map<String, Object> approval) {
        delegate.onApproval(approval);
    }

    @Override
    public void onError(String code, String message) {
        delegate.onError(code, message);
    }
}