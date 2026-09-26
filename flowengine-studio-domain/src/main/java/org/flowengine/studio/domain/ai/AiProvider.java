package org.flowengine.studio.domain.ai;

/**
 * AI 供应商输出端口。
 *
 * 应用层只依赖该端口，供应商切换不会扩散到 Studio 用例和 HTTP 接口。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
public interface AiProvider {
    /** 当前适配器支持的协议类型。 */
    AiProviderType type();

    /** 执行一次受约束的文本生成。 */
    AiTextResult generate(AiProviderConfig config, AiTextRequest request);

    /**
     * 流式执行文本生成；适配器必须在返回前释放网络资源。
     * 生成取消、超时和上游错误均通过 AiProviderException 结束，不返回伪造内容。
     */
    void stream(AiProviderConfig config, AiTextRequest request, AiTextStreamListener listener);
}
