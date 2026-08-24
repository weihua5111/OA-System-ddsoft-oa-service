package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaServiceDetailPO;

import java.util.List;

/**
 * 服务详情 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaServiceDetailMapper extends BaseMapper<OaServiceDetailPO> {

    /**
     * 根据服务ID查询详情列表
     */
    List<OaServiceDetailPO> selectByServiceId(@Param("serviceId") String serviceId);

    /**
     * 根据服务ID和类型查询详情
     */
    OaServiceDetailPO selectByServiceIdAndType(@Param("serviceId") String serviceId,
                                                @Param("detailType") String detailType);

    /**
     * 根据服务ID删除详情(逻辑删除)
     */
    int deleteByServiceId(@Param("serviceId") String id);
}
