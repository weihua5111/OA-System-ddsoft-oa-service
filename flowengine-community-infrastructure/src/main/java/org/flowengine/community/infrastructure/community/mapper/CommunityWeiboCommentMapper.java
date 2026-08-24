package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.CommunityWeiboPO;

/**
 * 微博评论 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CommunityWeiboCommentMapper extends BaseMapper<CommunityWeiboPO> {

    /**
     * 分页查询微博评论列表
     */
    IPage<CommunityWeiboPO> selectCommentPage(
            Page<?> page,
            @Param("weiboId") Long weiboId,
            @Param("userId") String userId);

    /**
     * 查询评论总数
     */
    int countByWeiboId(@Param("weiboId") Long weiboId);
}
