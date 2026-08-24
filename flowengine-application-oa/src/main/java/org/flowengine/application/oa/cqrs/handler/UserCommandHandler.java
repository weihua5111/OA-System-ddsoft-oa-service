package org.flowengine.application.oa.cqrs.handler;

import org.flowengine.domain.repository.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 占位：CQRS 真实实现已迁出到独立模块 {@code flowengine-cqrs}。
 * <p>
 * 本文件保留仅为防止外部误引用导致编译失败。已移除 {@code @Component} 以避免污染 Spring 容器。
 *
 * @deprecated 2026-07-25 请使用 {@code flowengine-cqrs} 模块中的 UserCommandHandler。
 */
@Deprecated
public final class UserCommandHandler {

    private static final Logger log = LoggerFactory.getLogger(UserCommandHandler.class);

    @SuppressWarnings("unused")
    private final UserRepository userRepository;

    public UserCommandHandler(UserRepository userRepository) {
        this.userRepository = userRepository;
        log.info("OA-UserCommandHandler 占位类被实例化（请使用 flowengine-cqrs 的实现）");
    }
}
