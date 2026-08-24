package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.CommunityGroupApplyPO;

/**
 * 社区小组申请 Mapper 接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CommunityGroupApplyMapper extends BaseMapper<CommunityGroupApplyPO> {

    /**
     * 分页查询申请列表
     *
     * @param page        分页对象
     * @param groupId     小组ID
     * @param applyStatus 申请状态
     * @param applyType   申请类型
     * @return 申请分页列表
     */
    IPage<CommunityGroupApplyPO> selectApplyPage(Page<CommunityGroupApplyPO> page,
                                                  @Param("groupId") Long groupId,
                                                  @Param("applyStatus") String applyStatus,
                                                  @Param("applyType") String applyType);

    /**
     * 查询用户的申请记录
     *
     * @param page   分页对象
     * @param userId 用户ID
     * @return 申请记录列表
     */
    IPage<CommunityGroupApplyPO> selectUserAppliesPage(Page<CommunityGroupApplyPO> page,
                                                        @Param("userId") String userId);

    /**
     * 查询用户在小组的申请记录
     *
     * @param groupId 小组ID
     * @param userId  用户ID
     * @return 申请记录
     */
    CommunityGroupApplyPO selectByGroupAndUser(@Param("groupId") Long groupId,
                                                @Param("userId") String userId);

    /**
     * 查询待处理的申请数量
     *
     * @param groupId 小组ID
     * @return 待处理数量
     */
    Integer selectPendingCount(@Param("groupId") Long groupId);
}
