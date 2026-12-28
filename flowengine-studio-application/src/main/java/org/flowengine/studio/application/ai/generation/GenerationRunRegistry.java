package org.flowengine.studio.application.ai.generation;

import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;

/**
 * 运行中生成 run 注册表：runId → 取消令牌，供显式 cancel 端点与 SSE 断开/超时传播取消。
 * 20261227-chenweihua STUDIO-AI-08 WP1
 */
@Component
public class GenerationRunRegistry {

    private final ConcurrentHashMap<String, GenerationCancelToken> active = new ConcurrentHashMap<>();

    public void register(String runId, GenerationCancelToken token) {
        if (runId != null && token != null) {
            active.put(runId, token);
        }
    }

    public void unregister(String runId, GenerationCancelToken token) {
        if (runId != null) {
            active.remove(runId, token);
        }
    }

    /** 取消运行中的 run；返回 false 表示 run 不存在或已结束。 */
    public boolean cancel(String runId) {
        if (runId == null) {
            return false;
        }
        GenerationCancelToken token = active.get(runId);
        if (token == null) {
            return false;
        }
        token.cancel();
        return true;
    }

    public boolean isActive(String runId) {
        return runId != null && active.containsKey(runId);
    }

    public int activeCount() {
        return active.size();
    }
}
