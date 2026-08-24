package org.flowengine.admin.infrastructure.business.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.business.service.entity.ServiceSpecialPO;

import java.util.List;

/**
 * 服务专题 Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface ServiceSpecialMapper extends BaseMapper<ServiceSpecialPO> {

    /**
     * 分页查询服务专题
     */
    IPage<ServiceSpecialPO> selectServiceSpecialPage(Page<ServiceSpecialPO> page, @Param("keyword") String keyword);

    /**
     * 根据ID查询服务专题
     */
    ServiceSpecialPO selectServiceSpecialById(@Param("id") String id);

    /**
     * 新增服务专题
     */
    int insertServiceSpecial(ServiceSpecialPO serviceSpecial);

    /**
     * 更新服务专题
     */
    int updateServiceSpecial(ServiceSpecialPO serviceSpecial);

    /**
     * 删除服务专题(逻辑删除)
     */
    int deleteServiceSpecial(@Param("id") String id, @Param("updateBy") String updateBy, @Param("updateTime") java.time.LocalDateTime updateTime);

    /**
     * 查询服务专题总数
     */
    Long selectServiceSpecialCount();

    /**
     * 查询所有服务专题(不分页)
     */
    List<ServiceSpecialPO> selectServiceSpecialAll();

    /**
     * 根据栏目ID查询服务专题
     */
    List<ServiceSpecialPO> selectServiceSpecialByColumnId(@Param("columnId") String columnId);
}
