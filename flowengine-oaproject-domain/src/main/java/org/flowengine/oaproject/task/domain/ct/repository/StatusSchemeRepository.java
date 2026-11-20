package org.flowengine.oaproject.task.domain.ct.repository;

import org.flowengine.oaproject.task.domain.ct.statemachine.StatusScheme;

/**
 * 20261116-chenweihua：状态方案仓储（ct 重构 T0-04）
 * 方案优先级（项目覆盖 > 类型覆盖 > 全局默认）由应用层选择 schemeId。
 */
public interface StatusSchemeRepository {

    /** 全局默认方案（scope=GLOBAL） */
    StatusScheme loadDefault();

    /** 项目覆盖方案；不存在返回 null */
    StatusScheme loadByProject(Long projectId);

    /** 类型覆盖方案；不存在返回 null */
    StatusScheme loadByType(String typeCode);

    StatusScheme load(Long schemeId);
}