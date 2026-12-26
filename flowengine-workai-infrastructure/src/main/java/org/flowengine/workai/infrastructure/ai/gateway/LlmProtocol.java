package org.flowengine.workai.infrastructure.ai.gateway;

import java.util.List;

import org.flowengine.workai.domain.port.AiLlmGateway.ChatMessage;
import org.flowengine.workai.domain.port.AiLlmGateway.StreamResult;
import org.flowengine.workai.domain.port.AiLlmGateway.ToolSpec;
import org.flowengine.workai.domain.port.WaStreamListener;

/**
 * 模型协议适配 SPI：只负责「一次」上游请求的线协议（请求体、状态码分类、响应解析）。
 *
 * <p>重试/退避、限流、超时策略由外层网关统一施加，新增原生协议时
 * 只需新增一个实现并按 {@link #type()} 注册，无需重写弹性逻辑。
 * 当前提供 OpenAI 兼容（{@link OpenAiCompatibleProtocol}）与 Anthropic 原生
 * （{@link AnthropicProtocol}）两种实现。
 *
 * <p>约定：可重试失败（连接失败/429/5xx，且尚未开始消费流）抛 {@link GatewayRetryableException}；
 * 不可重试失败（4xx/读超时/流中途断开/取消）直接抛 {@code WaChatException}。
 */
public interface LlmProtocol {

    /** 协议类型标识，对应 provider.type（忽略大小写），如 OPENAI_COMPATIBLE */
    String type();

    /** 单次尝试：流式对话（聚合工具调用增量并回调用量/结束） */
    StreamResult stream(ProtocolRequest request, List<ChatMessage> messages, List<ToolSpec> tools,
                        int maxTokens, Double temperature, WaStreamListener listener);

    /** 单次尝试：文本向量化 */
    List<List<Float>> embed(ProtocolRequest request, List<String> inputs);
}
