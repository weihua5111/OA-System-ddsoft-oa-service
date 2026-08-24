package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaTopicPO;

/**
 * OA专题Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaTopicMapper extends BaseMapper<OaTopicPO> {

    /**
     * 分页查询专题列表
     */
    IPage<OaTopicPO> selectTopicPage(Page<?> page,
                                     @Param("keyword") String keyword,
                                     @Param("type") String type,
                                     @Param("status") String status);

    /**
     * 根据ID查询专题详情
     */
    OaTopicPO selectTopicDetailById(@Param("id") String id);

    /**
     * 增加浏览量
     */
    int incrementViewCount(@Param("id") String id);
}
