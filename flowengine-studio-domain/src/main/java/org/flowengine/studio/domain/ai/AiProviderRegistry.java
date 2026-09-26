package org.flowengine.studio.domain.ai;

/**
 * Provider 注册与选择端口。
 *
 * 应用层按配置声明的协议选择适配器；不存在对应适配器时必须失败，不允许隐式切换供应商。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
public interface AiProviderRegistry {
    /** 根据协议类型获取唯一适配器；无法获取时抛出明确错误。 */
    AiProvider require(AiProviderType type);
}
