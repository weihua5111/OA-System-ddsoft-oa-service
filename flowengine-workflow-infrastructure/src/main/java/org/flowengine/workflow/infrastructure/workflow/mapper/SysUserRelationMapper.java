package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.workflow.persistence.SysUserRelationPO;

import java.util.List;

/**
 * 用户上下级关系 Mapper —— 对应表 sys_user_relation。
 *
 * <p>20260805-P0-fix (#20)：提供最小可用的查询接口。
 * 性能优化：
 * <ul>
 *   <li>idx_user_relation_user / idx_user_relation_parent 索引已建</li>
 *   <li>所有方法都带 del_flag='0' 过滤</li>
 * </ul>
 *
 * @author weihua
 * @since 2026-08-05
 */
@Mapper
public interface SysUserRelationMapper extends BaseMapper<SysUserRelationPO> {

    /**
     * 查某用户的所有上级（按 id 升序取第一个）。
     */
    @Select("SELECT id, user_id, parent_user_id, tenant_id, del_flag, create_time, update_time " +
            "FROM sys_user_relation WHERE user_id = #{userId} AND del_flag = '0' ORDER BY id ASC")
    List<SysUserRelationPO> selectByUserId(@Param("userId") Long userId);

    /**
     * 查某上级的所有下属（用于"指定步骤主办人上级"等反向查询）。
     */
    @Select("SELECT id, user_id, parent_user_id, tenant_id, del_flag, create_time, update_time " +
            "FROM sys_user_relation WHERE parent_user_id = #{parentUserId} AND del_flag = '0' ORDER BY id ASC")
    List<SysUserRelationPO> selectByParentUserId(@Param("parentUserId") Long parentUserId);
}
