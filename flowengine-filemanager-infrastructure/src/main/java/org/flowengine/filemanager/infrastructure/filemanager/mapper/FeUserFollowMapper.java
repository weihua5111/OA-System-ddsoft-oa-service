package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeUserFollowPO;

import java.util.List;
import java.util.Map;

/**
 * Mapper
 */
@Mapper
public interface FeUserFollowMapper {

    /**
     */
    FeUserFollowPO selectById(@Param("id") Long id);

    /**
     */
    FeUserFollowPO selectByUserAndTarget(@Param("userId") String userId,
                                         @Param("followType") String followType,
                                         @Param("followId") String followId);

    /**
     */
    List<Map<String, Object>> selectFollowingList(@Param("userId") String userId,
                                                  @Param("followType") String followType,
                                                  @Param("offset") int offset,
                                                  @Param("limit") int limit);

    /**
     */
    Integer selectFollowingListCount(@Param("userId") String userId,
                                    @Param("followType") String followType);

    /**
     */
    List<Map<String, Object>> selectFollowersList(@Param("followId") String followId,
                                                   @Param("followType") String followType,
                                                   @Param("offset") int offset,
                                                   @Param("limit") int limit);

    /**
     */
    Integer selectFollowersListCount(@Param("followId") String followId,
                                     @Param("followType") String followType);

    /**
     */
    Integer selectFollowingCount(@Param("userId") String userId);

    /**
     */
    Integer selectFollowersCount(@Param("followId") String followId,
                                 @Param("followType") String followType);

    /**
     */
    int insert(FeUserFollowPO po);

    /**
     */
    int deleteById(@Param("id") Long id);

    /**
     */
    int deleteByUserAndTarget(@Param("userId") String userId,
                               @Param("followType") String followType,
                               @Param("followId") String followId);

    /**
     */
    Integer checkIsFollowing(@Param("userId") String userId,
                             @Param("followType") String followType,
                             @Param("followId") String followId);
}
