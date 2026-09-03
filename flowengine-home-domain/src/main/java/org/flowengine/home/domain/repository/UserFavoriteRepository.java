package org.flowengine.home.domain.repository;

import java.util.List;
import java.util.Map;

/**
 * 用户收藏仓储接口（领域层端口）。
 *
 * <p>{@code selectByUserId} 返回联表 sys_user/sys_dept 的视图结果，因此类型为 {@code Map<String,Object>}
 * —— 这是设计意图而非漏抽象：列表展示本身就是 read-model，不应反向包装进聚合根。
 *
 * @author 陈伟华
 * @since 2026-09-03
 */
public interface UserFavoriteRepository {

    /** 分页查询用户的收藏视图（含被收藏人头像/部门等展示字段），按收藏时间倒序 */
    List<Map<String, Object>> selectByUserId(String userId, String keyword, int offset, int limit);

    /** 该用户收藏总数 */
    int countByUserId(String userId);

    /** 检查 (userId, favoriteUserId) 是否已存在有效收藏 */
    boolean exists(String userId, String favoriteUserId);

    /**
     * 幂等加入收藏：已存在则刷新冗余名称，不存在则 INSERT。
     * 数据库层 {@code ON CONFLICT} 同时适配 PostgreSQL 与 MySQL。
     */
    boolean add(String userId, String favoriteUserId, String favoriteUserName, String createBy);

    /** 逻辑删除收藏；返回是否成功 */
    boolean remove(String userId, String favoriteUserId);
}
