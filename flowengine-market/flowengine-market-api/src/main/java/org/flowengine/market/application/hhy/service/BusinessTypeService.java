package org.flowengine.market.application.hhy.service;

import org.flowengine.market.infrastructure.persistence.BusinessTypePO;

import java.util.List;

/**
 * 业务类型服务接口
 *
 * @author 陈伟华
 */
public interface BusinessTypeService {

    /**
     * 查询所有业务类型列表
     */
    List<BusinessTypePO> findAll();

    /**
     * 根据ID查询业务类型
     */
    BusinessTypePO findById(Long id);

    /**
     * 创建业务类型
     */
    Long create(BusinessTypePO businessType);

    /**
     * 更新业务类型
     */
    void update(Long id, BusinessTypePO businessType);

    /**
     * 删除业务类型
     */
    void delete(Long id);
}
