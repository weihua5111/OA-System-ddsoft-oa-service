package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaServiceSpecialPO;

/**
 * 服务专题 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaServiceSpecialMapper extends BaseMapper<OaServiceSpecialPO> {

    /**
     * 分页查询服务专题列表
     */
    IPage<OaServiceSpecialPO> selectServiceSpecialPage(Page<?> page,
                                                        @Param("keyword") String keyword,
                                                        @Param("comprehensiveColumnId") String comprehensiveColumnId,
                                                        @Param("comprehensiveType") String comprehensiveType);

    /**
     * 查询所有服务专题
     */
    IPage<OaServiceSpecialPO> selectAllServiceSpecialPage(Page<?> page);
}
