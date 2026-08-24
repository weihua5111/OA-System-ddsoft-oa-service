package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.CommunityGroupPO;

import java.util.List;

/**
 * 社区小组 Mapper 接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CommunityGroupMapper extends BaseMapper<CommunityGroupPO> {

    /**
     * 分页查询小组列表
     *
     * @param page      分页对象
     * @param keyword   关键词
     * @param groupType 小组类型
     * @param categoryId 分类ID
     * @param status    状态
     * @return 小组分页列表
     */
    IPage<CommunityGroupPO> selectGroupPage(Page<CommunityGroupPO> page,
                                           @Param("keyword") String keyword,
                                           @Param("groupType") String groupType,
                                           @Param("categoryId") Long categoryId,
                                           @Param("status") String status);

    /**
     * 根据关键词搜索小组
     *
     * @param page    分页对象
     * @param keyword 关键词
     * @return 搜索结果
     */
    IPage<CommunityGroupPO> searchGroupPage(Page<CommunityGroupPO> page,
                                            @Param("keyword") String keyword);

    /**
     * 查询用户创建/加入的小组列表
     *
     * @param page  分页对象
     * @param userId 用户ID
     * @return 小组列表
     */
    IPage<CommunityGroupPO> selectMyGroupsPage(Page<CommunityGroupPO> page,
                                               @Param("userId") String userId);

    /**
     * 查询热度排行前N的小组
     *
     * @param page  分页对象
     * @param categoryId 分类ID
     * @return 小组列表
     */
    IPage<CommunityGroupPO> selectHotGroupsPage(Page<CommunityGroupPO> page,
                                                 @Param("categoryId") Long categoryId);

    /**
     * 根据ID查询小组详情（包含描述信息）
     *
     * @param id 小组ID
     * @return 小组详情
     */
    CommunityGroupPO selectGroupDetailById(@Param("id") Long id);

    /**
     * 批量更新小组成员数量
     *
     * @param groupIds 小组ID列表
     */
    void batchUpdateMemberCount(@Param("groupIds") List<Long> groupIds);

    /**
     * 批量更新小组文章数量
     *
     * @param groupIds 小组ID列表
     */
    void batchUpdateArticleCount(@Param("groupIds") List<Long> groupIds);

    /**
     * 批量更新小组关注数量
     *
     * @param groupIds 小组ID列表
     */
    void batchUpdateFollowCount(@Param("groupIds") List<Long> groupIds);
}
