package org.flowengine.home.infrastructure.home.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 分组-用户关联 Mapper。
 *
 * <p>SQL 全部以 {@code Map<String,Object>} 返回，因为 select 要联表 sys_user/sys_dept 拉展示字段。
 *
 * @author 陈伟华
 * @since 2026-09-03
 */
@Mapper
public interface FeUserGroupUserMapper {

    /** 按分组 ID 分页查询成员，联表 sys_user/sys_dept */
    List<Map<String, Object>> selectUsersByGroupId(@Param("groupId") Long groupId,
                                                   @Param("offset") int offset,
                                                   @Param("limit") int limit);

    /** 统计分组有效成员数 */
    int countByGroupId(@Param("groupId") Long groupId);

    /**
     * 幂等加入分组：已存在则 del_flag 重置为 '0'，否则插入。
     * SQL 使用 {@code ON CONFLICT} 适配 PostgreSQL/MySQL。
     */
    int insertGroupUser(@Param("groupId") Long groupId, @Param("userId") String userId, @Param("createBy") String createBy);

    /** 逻辑移除成员 */
    int deleteGroupUser(@Param("groupId") Long groupId, @Param("userId") String userId);
}
