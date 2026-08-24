package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeUserFollowPO;

import java.util.List;
import java.util.Map;

/**
 * 20260603-用户关注 Mapper
 */
@Mapper
public interface FeUserFollowMapper {

    /**
     * 20260603-根据ID查询
     */
    FeUserFollowPO selectById(@Param("id") Long id);

    /**
     * 20260603-查询关注记录（用户对某个目标的关注）
     */
    FeUserFollowPO selectByUserAndTarget(@Param("userId") String userId,
                                         @Param("followType") String followType,
                                         @Param("followId") String followId);

    /**
     * 20260603-查询用户的关注列表
     */
    List<Map<String, Object>> selectFollowingList(@Param("userId") String userId,
                                                  @Param("followType") String followType,
                                                  @Param("offset") int offset,
                                                  @Param("limit") int limit);

    /**
     * 20260603-查询用户的关注列表总数
     */
    Integer selectFollowingListCount(@Param("userId") String userId,
                                    @Param("followType") String followType);

    /**
     * 20260603-查询目标的所有粉丝列表
     */
    List<Map<String, Object>> selectFollowersList(@Param("followId") String followId,
                                                   @Param("followType") String followType,
                                                   @Param("offset") int offset,
                                                   @Param("limit") int limit);

    /**
     * 20260603-查询目标的所有粉丝总数
     */
    Integer selectFollowersListCount(@Param("followId") String followId,
                                     @Param("followType") String followType);

    /**
     * 20260603-查询用户关注的数量
     */
    Integer selectFollowingCount(@Param("userId") String userId);

    /**
     * 20260603-查询目标的粉丝数量
     */
    Integer selectFollowersCount(@Param("followId") String followId,
                                 @Param("followType") String followType);

    /**
     * 20260603-插入关注记录
     */
    int insert(FeUserFollowPO po);

    /**
     * 20260603-删除关注记录（逻辑删除）
     */
    int deleteById(@Param("id") Long id);

    /**
     * 20260603-删除关注记录（根据用户和目标）
     */
    int deleteByUserAndTarget(@Param("userId") String userId,
                               @Param("followType") String followType,
                               @Param("followId") String followId);

    /**
     * 20260603-检查是否已关注
     */
    Integer checkIsFollowing(@Param("userId") String userId,
                             @Param("followType") String followType,
                             @Param("followId") String followId);
}
