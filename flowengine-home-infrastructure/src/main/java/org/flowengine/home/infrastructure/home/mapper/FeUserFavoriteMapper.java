package org.flowengine.home.infrastructure.home.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.home.domain.model.home.view.UserFavoriteSummary;

import java.util.List;

/**
 * 用户收藏 Mapper。
 *
 * <p>SQL 投影到 {@link UserFavoriteSummary} record,
 * 由 MyBatis 全参数构造器 binding 注入字段。
 */
@Mapper
public interface FeUserFavoriteMapper {

    /** 分页查询某用户收藏的人员，联表 sys_user/sys_dept 拉出展示字段 */
    List<UserFavoriteSummary> selectFavoritesByUserId(@Param("userId") String userId,
                                                     @Param("keyword") String keyword,
                                                     @Param("offset") int offset,
                                                     @Param("limit") int limit);

    /** 统计该用户收藏数量 */
    int countByUserId(@Param("userId") String userId);

    /** 取回全部有效收藏 ID（回填比对用） */
    List<String> selectAllIdsByUserId(@Param("userId") String userId);

    /** 检查 (userId, favoriteUserId) 是否已收藏 */
    int checkFavoriteExists(@Param("userId") String userId, @Param("favoriteUserId") String favoriteUserId);

    /**
     * 幂等写入：存在则更新冗余字段并 del_flag='0'，不存在则 INSERT。
     * SQL 用 {@code ON CONFLICT} 同时适配 PostgreSQL 与 MySQL。
     */
    int insertFavorite(@Param("userId") String userId,
                       @Param("favoriteUserId") String favoriteUserId,
                       @Param("favoriteUserName") String favoriteUserName,
                       @Param("createBy") String createBy);

    /** 逻辑删除收藏 */
    int deleteFavorite(@Param("userId") String userId, @Param("favoriteUserId") String favoriteUserId);

    /** 整体替换前置清空：逻辑删除该用户全部有效收藏 */
    int clearFavorite(@Param("userId") String userId);

    /** 批量写入收藏，只保留 sys_user 中真实存在的用户 */
    int batchInsertFavorite(@Param("userId") String userId,
                            @Param("userIds") List<String> favoriteUserIds,
                            @Param("createBy") String createBy);
}
