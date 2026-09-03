package org.flowengine.home.infrastructure.home.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.home.infrastructure.home.entity.FeUserGroupPO;

import java.util.List;

/**
 * 用户分组 Mapper。
 *
 * <p>归属基础设施层，与表 {@code fe_user_group} 对应；返回 PO 完整字段。
 *
 * @author 陈伟华
 * @since 2026-09-03
 */
@Mapper
public interface FeUserGroupMapper {

    /** 按用户 ID 取所有有效分组，按 sort_order 升序 */
    List<FeUserGroupPO> selectByUserId(@Param("userId") String userId);

    /** 按主键查单个分组 */
    FeUserGroupPO selectById(@Param("groupId") Long groupId);

    /** 新增；返回受影响行数 */
    int insertGroup(FeUserGroupPO group);

    /** 按主键更新分组名/排序/父分组 */
    int updateGroup(FeUserGroupPO group);

    /** 逻辑删除（限定 userId，避免误删他人分组） */
    int deleteGroup(@Param("groupId") Long groupId, @Param("userId") String userId);

    /** 统计该用户分组数量 */
    int countByUserId(@Param("userId") String userId);
}
