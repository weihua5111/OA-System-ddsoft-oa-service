package org.flowengine.studio.domain.ai;

/**
 * AI 首期节点类型枚举（历史协议兼容保留）。
 *
 * 允许生成的组件类型唯一真源已迁移到 Studio Catalog 快照
 * （spec/studio/catalog/v1/catalog.json），由应用层 {@code StudioCatalogValidator} 校验，
 * 不再以本枚举作为白名单边界。保留枚举仅为兼容既有调用方构造器。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
public enum AiNodeType {
    RECT,
    ELLIPSE,
    TEXT,
    BUTTON,
    INPUT,
    TEXTAREA,
    SELECT,
    IMAGE,
    ICON,
    DIVIDER,
    AVATAR,
    BADGE,
    TAG,
    CARD,
    TABS,
    NAV,
    TABLE,
    FRAME,
    GROUP
}
