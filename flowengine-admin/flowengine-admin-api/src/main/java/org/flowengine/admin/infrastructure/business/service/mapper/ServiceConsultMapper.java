package org.flowengine.admin.infrastructure.business.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.business.service.entity.ServiceConsultPO;

/**
 * 服务咨询 Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface ServiceConsultMapper extends BaseMapper<ServiceConsultPO> {

    /**
     * 分页查询服务咨询
     */
    IPage<ServiceConsultPO> selectServiceConsultPage(Page<ServiceConsultPO> page, @Param("serviceId") String serviceId);

    /**
     * 根据ID查询服务咨询
     */
    ServiceConsultPO selectServiceConsultById(@Param("id") String id);

    /**
     * 新增服务咨询
     */
    int insertServiceConsult(ServiceConsultPO serviceConsult);

    /**
     * 更新服务咨询(回复)
     */
    int updateServiceConsult(ServiceConsultPO serviceConsult);

    /**
     * 删除服务咨询(逻辑删除)
     */
    int deleteServiceConsult(@Param("id") String id, @Param("updateBy") String updateBy, @Param("updateTime") java.time.LocalDateTime updateTime);

    /**
     * 查询服务咨询总数
     */
    Long selectServiceConsultCount(@Param("serviceId") String serviceId);
}
