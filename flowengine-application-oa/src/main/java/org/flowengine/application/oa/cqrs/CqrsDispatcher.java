package org.flowengine.application.oa.cqrs;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 占位：CqrsDispatcher 已迁出到独立模块 {@code flowengine-cqrs}。
 * <p>
 * 本文件保留仅为防止 {@code org.flowengine.application.oa.cqrs} 包路径被外部误引用导致编译失败。
 * 实际功能请使用 {@code org.flowengine.application.cqrs.CqrsDispatcher}（flowengine-cqrs 模块）。
 *
 * @deprecated 2026-07-25 本占位将被移除，请使用 {@code flowengine-cqrs} 模块的 CqrsDispatcher。
 */
@Deprecated
public final class CqrsDispatcher {

    private static final Logger log = LoggerFactory.getLogger(CqrsDispatcher.class);

    private CqrsDispatcher() {
        // no-op
    }

    /**
     * 兼容性 no-op 方法。
     * 真实实现已迁至 {@code flowengine-cqrs} 模块。
     */
    public static void touch() {
        log.debug("org.flowengine.application.oa.cqrs.CqrsDispatcher 是占位类，真实实现见 flowengine-cqrs");
    }
}
