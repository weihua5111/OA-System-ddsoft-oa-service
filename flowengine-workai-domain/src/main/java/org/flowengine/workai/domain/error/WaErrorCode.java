package org.flowengine.workai.domain.error;

/**
 * WorkAi 对话链路的稳定错误码。
 *
 * <p>错误码要能被前端分支消费（例如「未配置」引导去后台、「额度不足」提示找管理员），
 * 所以不允许用自由文本表达失败原因 —— 文案随时会改，码不能。
 */
public enum WaErrorCode {

    /** 未配置任何可用模型（base-url / api-key / model 缺项，或供应商目录为空） */
    AI_PROVIDER_UNCONFIGURED,
    /** 全局并发与队列都满了 */
    AI_BUSY,
    /** 上游超时 */
    AI_TIMEOUT,
    /** 上游返回非 2xx 或协议解析失败 */
    AI_UPSTREAM_ERROR,
    /** 请求本身不合法（空内容、不支持的模型等） */
    AI_INVALID_REQUEST,
    /** 调用方主动中断 */
    AI_ABORTED,
    /** 其他未归类的内部错误 */
    AI_INTERNAL_ERROR
}
