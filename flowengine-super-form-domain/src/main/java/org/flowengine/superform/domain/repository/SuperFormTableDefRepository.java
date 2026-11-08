package org.flowengine.superform.domain.repository;

import org.flowengine.superform.domain.model.entity.SuperFormTableDef;

/**
 * 超级表格定义仓储接口（DDD Domain 层）
 * <p>
 * 20261108-chenweihua：新增超级表格定义仓储接口。
 */
public interface SuperFormTableDefRepository {

    /** 根据 avue 配置ID查询定义 */
    SuperFormTableDef selectByConfigId(Long configId);

    /** 新增 */
    int insert(SuperFormTableDef entity);

    /** 更新 */
    int updateById(SuperFormTableDef entity);
}
