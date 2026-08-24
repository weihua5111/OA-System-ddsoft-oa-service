package org.flowengine.business.domain.repository;

import org.flowengine.business.domain.po.FeBusinessSpecialPO;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.util.List;

/**
 * 业务专题仓储接口（定义在 Domain 层，委托 Infrastructure 实现）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface BusinessSpecialRepository {

    /**
     * 分页查询专题列表
     */
    IPage<FeBusinessSpecialPO> selectPage(Page<FeBusinessSpecialPO> page, FeBusinessSpecialPO dto);

    /**
     * 根据ID查询专题详情
     */
    FeBusinessSpecialPO selectById(Long id);

    /**
     * 根据专题编码查询
     */
    FeBusinessSpecialPO selectByCode(String specialCode);

    /**
     * 查询启用的专题列表
     */
    IPage<FeBusinessSpecialPO> selectEnabledPage(Page<FeBusinessSpecialPO> page);

    /**
     * 根据专题ID列表查询专题
     */
    List<FeBusinessSpecialPO> selectByIds(List<Long> ids);

    /**
     * 查询所有启用的专题
     */
    List<FeBusinessSpecialPO> selectAllEnabled();

    /**
     * 插入专题
     */
    void insert(FeBusinessSpecialPO po);

    /**
     * 更新专题
     */
    void updateById(FeBusinessSpecialPO po);

    /**
     * 删除专题
     */
    void deleteById(Long id);
}
