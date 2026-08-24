package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaPlatformDetailPO;

import java.util.List;

/**
 * 平台详情 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaPlatformDetailMapper extends BaseMapper<OaPlatformDetailPO> {

    /**
     * 根据平台ID查询详情列表
     */
    List<OaPlatformDetailPO> selectByPlatformId(@Param("platformId") String platformId);

    /**
     * 根据平台ID和类型查询详情
     */
    OaPlatformDetailPO selectByPlatformIdAndType(@Param("platformId") String platformId,
                                                   @Param("detailType") String detailType);

    /**
     * 根据平台ID删除详情(逻辑删除)
     */
    int deleteByPlatformId(@Param("platformId") String platformId);
}
