package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaSpecialColumnPO;

import java.util.List;

/**
 * 专题栏目 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaSpecialColumnMapper extends BaseMapper<OaSpecialColumnPO> {

    /**
     * 查询所有启用的栏目
     */
    List<OaSpecialColumnPO> selectEnabledColumns(@Param("status") Integer status);
}
