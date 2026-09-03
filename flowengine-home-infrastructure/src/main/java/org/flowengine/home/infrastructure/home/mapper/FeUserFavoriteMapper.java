package org.flowengine.home.infrastructure.home.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 用户收藏 Mapper。
 *
 * <p>SQL 全部以 {@code Map<String,Object>} 返回，因为 select 涉及与 sys_user/sys_dept 的联表，
 * 视图模型不直接对应任何 PO。
 *
 * @author 陈伟华
 * @since 2026-09-03
 */
@Mapper
public interface FeUserFavoriteMapper {

    /** 分页查询某用户收藏的人员，联表 sys_user/sys_dept 拉出展示字段 */
    List<Map<String, Object>> selectFavoritesByUserId(@Param("userId") String userId,
                                                      @Param("keyword") String keyword,
                                                      @Param("offset") int offset,
                                                      @Param("limit") int limit);

    /** 统计该用户收藏数量 */
    int countByUserId(@Param("userId") String userId);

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
}
