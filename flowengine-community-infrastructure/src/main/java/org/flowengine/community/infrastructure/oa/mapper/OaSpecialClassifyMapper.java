package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaSpecialClassifyPO;

import java.util.List;

/**
 * 专题分类 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaSpecialClassifyMapper extends BaseMapper<OaSpecialClassifyPO> {

    /**
     * 根据栏目ID查询分类列表
     */
    List<OaSpecialClassifyPO> selectByColumnId(@Param("columnId") String columnId);

    /**
     * 查询所有启用的分类
     */
    List<OaSpecialClassifyPO> selectEnabledClassifies(@Param("status") Integer status);
}
