package org.flowengine.avue.domain.repository;

import org.flowengine.avue.domain.model.entity.FeAvueBinding;

/**
 * 20261003-chenweihua：绑定关系仓储
 */
public interface FeAvueBindingRepository {

    /**
     * 按配置 ID 查绑定（只查未删除）
     */
    FeAvueBinding selectByConfigId(String configId);

    /**
     * 按表单 ID 反查绑定，供旧系统遗留跳转（formId → configId）使用
     */
    FeAvueBinding selectByFormId(String formId);

    int insert(FeAvueBinding entity);

    int updateById(FeAvueBinding entity);

    /**
     * 显式逻辑删除，不依赖 @TableLogic（与 AvueConfigRepositoryImpl 同一约定）
     */
    int deleteByConfigId(String configId);
}
