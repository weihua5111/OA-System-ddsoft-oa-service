package org.flowengine.appbusiness.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.business.domain.po.FeBusinessAuditConfigPO;

/**
 * 业务审核配置Mapper接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface FeBusinessAuditConfigMapper extends BaseMapper<FeBusinessAuditConfigPO> {

    /**
     * 分页查询审核配置列表
     */
    IPage<FeBusinessAuditConfigPO> selectAuditConfigPage(Page<FeBusinessAuditConfigPO> page, @Param("businessId") Long businessId);

    /**
     * 根据ID查询审核配置详情
     */
    FeBusinessAuditConfigPO selectAuditConfigById(@Param("id") Long id);

    /**
     * 根据业务ID和类型查询审核配置
     */
    FeBusinessAuditConfigPO selectAuditConfigByBusiness(@Param("businessId") Long businessId, @Param("businessType") String businessType);

    /**
     * 查询业务ID下的审核配置数量
     */
    Integer selectAuditConfigCountByBusinessId(@Param("businessId") Long businessId);
}
