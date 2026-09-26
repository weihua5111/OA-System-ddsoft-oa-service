package org.flowengine.studio.domain.ai;

/**
 * AI 首期允许生成的节点类型。
 *
 * 列表是后端协议的安全边界，不直接接受模型返回的任意组件类型。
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
