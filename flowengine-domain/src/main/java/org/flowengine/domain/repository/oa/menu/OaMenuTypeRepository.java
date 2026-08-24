package org.flowengine.domain.repository.oa.menu;

import org.flowengine.domain.model.oa.menu.aggregate.OaMenuType;

import java.util.List;
import java.util.Optional;

/**
 * OA菜单类型仓储接口
 * <p>
 * 定义在领域层，实现在基础设备层
 *
 * @author ChenWeihua
 */
public interface OaMenuTypeRepository {

    /**
     * 根据ID查询
     */
    Optional<OaMenuType> findById(Long id);

    /**
     * 根据编码查询
     */
    Optional<OaMenuType> findByTypeCode(String typeCode);

    /**
     * 查询所有菜单类型（不含删除）
     */
    List<OaMenuType> findAll();

    /**
     * 查询默认菜单类型
     */
    Optional<OaMenuType> findDefault();

    /**
     * 保存菜单类型
     */
    OaMenuType save(OaMenuType menuType);

    /**
     * 删除菜单类型
     */
    void deleteById(Long id);

    /**
     * 清除所有默认标记
     */
    void clearAllDefault();

    /**
     * 设置为默认
     */
    void setAsDefault(Long id);
}
