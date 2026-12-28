package org.flowengine.studio.application.ai.url;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 20261227-chenweihua STUDIO-AI-22：运行中 URL 复刻任务注册表（用于取消：终止抓取子进程并置取消标记）。
 */
@Component
public class UrlRunRegistry {

    private final Map<String, UrlCancelHandle> active = new ConcurrentHashMap<>();

    public UrlCancelHandle register(String runId) {
        UrlCancelHandle handle = new UrlCancelHandle();
        if (runId != null && !runId.isBlank()) {
            active.put(runId, handle);
        }
        return handle;
    }

    public void remove(String runId) {
        if (runId != null) {
            active.remove(runId);
        }
    }

    public UrlCancelHandle get(String runId) {
        return runId == null ? null : active.get(runId);
    }

    /** 取消运行中的任务；返回是否命中本地活动任务。 */
    public boolean cancel(String runId) {
        UrlCancelHandle handle = runId == null ? null : active.get(runId);
        if (handle == null) {
            return false;
        }
        handle.cancel();
        return true;
    }

    public int activeCount() {
        return active.size();
    }
}
