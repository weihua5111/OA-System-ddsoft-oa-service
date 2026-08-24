package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.CommunityGroupFollowPO;

/**
 * 社区小组关注 Mapper 接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CommunityGroupFollowMapper extends BaseMapper<CommunityGroupFollowPO> {

    /**
     * 查询用户关注的小组列表
     *
     * @param page   分页对象
     * @param userId 用户ID
     * @return 关注的小组列表
     */
    IPage<CommunityGroupFollowPO> selectFollowPage(Page<CommunityGroupFollowPO> page,
                                                   @Param("userId") String userId);

    /**
     * 查询用户是否关注了指定小组
     *
     * @param groupId 小组ID
     * @param userId  用户ID
     * @return 关注记录
     */
    CommunityGroupFollowPO selectByGroupAndUser(@Param("groupId") Long groupId,
                                                @Param("userId") String userId);

    /**
     * 查询小组的关注数量
     *
     * @param groupId 小组ID
     * @return 关注数量
     */
    Integer selectFollowCount(@Param("groupId") Long groupId);
}
