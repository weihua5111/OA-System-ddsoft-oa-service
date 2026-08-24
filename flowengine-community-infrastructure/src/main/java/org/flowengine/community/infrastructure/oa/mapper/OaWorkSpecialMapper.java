package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaWorkSpecialPO;

/**
 * 办事专题 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaWorkSpecialMapper extends BaseMapper<OaWorkSpecialPO> {

    /**
     * 分页查询办事专题列表
     */
    IPage<OaWorkSpecialPO> selectWorkSpecialPage(Page<?> page,
                                                  @Param("keyword") String keyword,
                                                  @Param("columnId") String columnId,
                                                  @Param("type") String type);

    /**
     * 查询所有办事专题
     */
    IPage<OaWorkSpecialPO> selectAllWorkSpecialPage(Page<?> page);
}
