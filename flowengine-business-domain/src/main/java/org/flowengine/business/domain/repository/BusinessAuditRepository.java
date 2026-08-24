package org.flowengine.business.domain.repository;

import org.flowengine.business.domain.po.FeBusinessAuditConfigPO;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.util.List;

/**
 * 业务审核配置仓储接口（定义在 Domain 层，委托 Infrastructure 实现）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface BusinessAuditRepository {

    /**
     * 分页查询审核配置列表
     */
    IPage<FeBusinessAuditConfigPO> selectPage(Page<FeBusinessAuditConfigPO> page, Long businessId);

    /**
     * 根据ID查询审核配置详情
     */
    FeBusinessAuditConfigPO selectById(Long id);

    /**
     * 根据业务ID和类型查询审核配置
     */
    FeBusinessAuditConfigPO selectByBusiness(Long businessId, String businessType);

    /**
     * 查询业务ID下的审核配置数量
     */
    Integer selectCountByBusinessId(Long businessId);

    /**
     * 根据ID列表查询审核配置
     */
    List<FeBusinessAuditConfigPO> selectByIds(List<Long> ids);

    /**
     * 插入审核配置
     */
    void insert(FeBusinessAuditConfigPO po);

    /**
     * 更新审核配置
     */
    void updateById(FeBusinessAuditConfigPO po);

    /**
     * 删除审核配置
     */
    void deleteById(Long id);
}
