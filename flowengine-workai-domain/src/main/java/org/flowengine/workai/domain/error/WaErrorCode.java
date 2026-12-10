package org.flowengine.workai.domain.error;

/**
 * WorkAi 对话链路的稳定错误码。
 *
 * <p>错误码要能被前端分支消费（例如「未配置」引导去后台、「额度不足」提示找管理员），
 * 所以不允许用自由文本表达失败原因 —— 文案随时会改，码不能。
 *
 * <p><b>与统一错误码契约的关系</b>：本枚举提供与
 * {@code org.flowengine.common.core.exception.ErrorCode} 完全相同的
 * {@code getCode()} / {@code getMessage()} 形状，但**不声明 implements**——
 * 本模块 pom 明确「刻意不引 lombok / mybatis / spring，保持零框架依赖才能让领域模型
 * 在任何容器里直接跑单测」，而 ErrorCode 位于 common-core，引入它会带来传递依赖、
 * 违背该既定设计。这是形状一致但名义类型未统一的**已知偏离**，
 * 彻底解决需把 ErrorCode 放到零依赖位置（属架构决策，见工作清单 T2.1b）。
 *
 * <p>{@code getCode()} 返回 {@code name()}，与 {@code WorkAiController.sendError} 里
 * {@code payload.put("code", code.name())} 实际下发的值完全一致，对外契约不变。
 *
 * <p>{@code getMessage()} 的文案**全部取自本仓已有文本**，不是新造：
 * 有固定文案的取自 {@link WaChatException} 的工厂方法与 Controller 的兜底文案，
 * 其余取自本枚举原有的 Javadoc 描述。{@link WaChatException} 的工厂方法改为引用这里，
 * 消除同一文案两处维护；因字符串逐字相同，对外输出不变。
 *
 * <p>{@code AI_INVALID_REQUEST} 的文案由调用方按具体原因传入（见
 * {@code WaChatException.invalidRequest(String)}），枚举里只存通用描述作兜底。
 */
public enum WaErrorCode {

    /** 未配置任何可用模型（base-url / api-key / model 缺项，或供应商目录为空） */
    AI_PROVIDER_UNCONFIGURED("尚未配置可用的模型，请联系管理员配置模型地址、密钥与模型名称"),
    /** 全局并发与队列都满了 */
    AI_BUSY("AI 服务繁忙，请稍后重试"),
    /** 上游超时 */
    AI_TIMEOUT("上游超时"),
    /** 上游返回非 2xx 或协议解析失败 */
    AI_UPSTREAM_ERROR("上游返回非 2xx 或协议解析失败"),
    /** 请求本身不合法（空内容、不支持的模型等） */
    AI_INVALID_REQUEST("请求本身不合法（空内容、不支持的模型等）"),
    /** 调用方主动中断 */
    AI_ABORTED("已停止生成"),
    /** 其他未归类的内部错误 */
    AI_INTERNAL_ERROR("对话失败，请稍后重试");

    private final String message;

    WaErrorCode(String message) {
        this.message = message;
    }

    /**
     * 错误码即枚举名。与 SSE error 事件里 {@code code} 字段的既有取值一致，
     * 前端分支消费方式不变。
     */
    public String getCode() {
        return name();
    }

    public String getMessage() {
        return message;
    }
}
