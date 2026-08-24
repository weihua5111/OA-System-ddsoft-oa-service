package org.flowengine.application.oa.cqrs.handler;

import org.flowengine.domain.repository.dept.DeptRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 占位：CQRS 真实实现已迁出到独立模块 {@code flowengine-cqrs}。
 *
 * @deprecated 2026-07-25 请使用 {@code flowengine-cqrs} 模块中的 DeptCommandHandler。
 */
@Deprecated
public final class DeptCommandHandler {

    private static final Logger log = LoggerFactory.getLogger(DeptCommandHandler.class);

    @SuppressWarnings("unused")
    private final DeptRepository deptRepository;

    public DeptCommandHandler(DeptRepository deptRepository) {
        this.deptRepository = deptRepository;
        log.info("OA-DeptCommandHandler 占位类被实例化（请使用 flowengine-cqrs 的实现）");
    }
}
