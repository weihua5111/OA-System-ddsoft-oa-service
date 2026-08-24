package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.CommunityGroupMemberPO;

/**
 * 社区小组成员 Mapper 接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CommunityGroupMemberMapper extends BaseMapper<CommunityGroupMemberPO> {

    /**
     * 分页查询小组成员列表
     *
     * @param page       分页对象
     * @param groupId    小组ID
     * @param identity   成员身份
     * @param keyword    关键词（用户名）
     * @return 成员分页列表
     */
    IPage<CommunityGroupMemberPO> selectMemberPage(Page<CommunityGroupMemberPO> page,
                                                   @Param("groupId") Long groupId,
                                                   @Param("identity") String identity,
                                                   @Param("keyword") String keyword);

    /**
     * 查询用户在小组中的身份
     *
     * @param groupId 小组ID
     * @param userId  用户ID
     * @return 成员信息
     */
    CommunityGroupMemberPO selectByGroupAndUser(@Param("groupId") Long groupId,
                                                @Param("userId") String userId);

    /**
     * 查询小组成员数量
     *
     * @param groupId 小组ID
     * @return 成员数量
     */
    Integer selectMemberCount(@Param("groupId") Long groupId);

    /**
     * 查询小组管理员数量
     *
     * @param groupId 小组ID
     * @return 管理员数量
     */
    Integer selectAdminCount(@Param("groupId") Long groupId);

    /**
     * 查询用户在多个小组中的身份
     *
     * @param userId   用户ID
     * @param groupIds 小组ID列表
     * @return 成员信息列表
     */
    java.util.List<CommunityGroupMemberPO> selectByUserAndGroups(@Param("userId") String userId,
                                                                   @Param("groupIds") java.util.List<Long> groupIds);
}
