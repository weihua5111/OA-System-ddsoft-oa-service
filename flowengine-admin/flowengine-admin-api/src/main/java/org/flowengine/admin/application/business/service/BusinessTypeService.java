package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.BusinessTypeEntity;

import java.util.List;

/**
 * 业务类型服务接口
 *
 * <p>20261214-恢复：原 market 模块的 BusinessTypeService 随 8cf7a1ca0 被删。</p>
 */
public interface BusinessTypeService {

    /**
     * 获取全部业务类型（按 sort 升序，逻辑删除的记录由 @TableLogic 自动排除）
     */
    List<BusinessTypeEntity> list();

    /**
     * 根据ID获取业务类型
     */
    BusinessTypeEntity getById(Long id);

    /**
     * 新增业务类型
     *
     * @return 新记录ID
     */
    Long create(BusinessTypeEntity businessType);

    /**
     * 修改业务类型
     */
    void update(Long id, BusinessTypeEntity businessType);

    /**
     * 删除业务类型（逻辑删除）
     */
    void delete(Long id);
}
