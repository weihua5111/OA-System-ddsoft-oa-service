package org.flowengine.workai.domain.port;

import org.flowengine.workai.domain.model.WaChatMessage;
import org.flowengine.workai.domain.model.WaProviderConfig;

import java.util.List;

/**
 * 模型调用端口。
 *
 * <p>只做一件事：把「一组有序消息」流式送给上游，并把增量回调给监听器。
 * 上下文裁剪、技能提示词拼接、额度校验都属于应用层职责，不进这里 ——
 * 换一个供应商（阿里云 / 方舟 / 自建 vLLM）时这些规则不该跟着重写。
 */
public interface WaChatProvider {

    /**
     * @param config         目标连接（含端点、模型名与凭证）
     * @param messages       首条通常是 system，其余按时间正序
     * @param maxOutputTokens 输出上限
     * @param listener       增量消费端
     */
    void stream(WaProviderConfig config, List<WaChatMessage> messages, int maxOutputTokens, WaStreamListener listener);
}
