package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.model.business.entity.IpWhitelist;

import java.util.List;

/**
 * IP白名单/黑名单Mapper接口
 */
@Mapper
public interface IpWhitelistMapper extends BaseMapper<IpWhitelist> {

    /**
     * 根据规则类型查询
     */
    @Select("""
        SELECT id, rule_type, rule_name, ip_address, ip_range_start, ip_range_end, cidr_mask,
               description, is_enabled, effective_start, effective_end,
               restrict_by_role, restrict_by_user, restrict_by_dept,
               role_ids, user_ids, dept_ids,
               priority, fail_count, fail_duration, sort,
               tenant_id, create_by, create_time, update_by, update_time, del_flag
        FROM sys_ip_whitelist
        WHERE del_flag = 0 AND rule_type = #{ruleType}
        ORDER BY priority DESC, sort
        """)
    List<IpWhitelist> selectByRuleType(@Param("ruleType") String ruleType);

    /**
     * 查询已启用的规则
     */
    @Select("""
        SELECT id, rule_type, rule_name, ip_address, ip_range_start, ip_range_end, cidr_mask,
               description, is_enabled, effective_start, effective_end,
               restrict_by_role, restrict_by_user, restrict_by_dept,
               role_ids, user_ids, dept_ids,
               priority, fail_count, fail_duration, sort,
               tenant_id, create_by, create_time, update_by, update_time, del_flag
        FROM sys_ip_whitelist
        WHERE del_flag = 0 AND is_enabled = '1'
        ORDER BY priority DESC, sort
        """)
    List<IpWhitelist> selectEnabled();

    /**
     * 查询所有白名单
     */
    @Select("""
        SELECT id, rule_type, rule_name, ip_address, ip_range_start, ip_range_end, cidr_mask,
               description, is_enabled, effective_start, effective_end,
               restrict_by_role, restrict_by_user, restrict_by_dept,
               role_ids, user_ids, dept_ids,
               priority, fail_count, fail_duration, sort,
               tenant_id, create_by, create_time, update_by, update_time, del_flag
        FROM sys_ip_whitelist
        WHERE del_flag = 0 AND rule_type = 'whitelist'
        ORDER BY priority DESC, sort
        """)
    List<IpWhitelist> selectWhitelist();

    /**
     * 查询所有黑名单
     */
    @Select("""
        SELECT id, rule_type, rule_name, ip_address, ip_range_start, ip_range_end, cidr_mask,
               description, is_enabled, effective_start, effective_end,
               restrict_by_role, restrict_by_user, restrict_by_dept,
               role_ids, user_ids, dept_ids,
               priority, fail_count, fail_duration, sort,
               tenant_id, create_by, create_time, update_by, update_time, del_flag
        FROM sys_ip_whitelist
        WHERE del_flag = 0 AND rule_type = 'blacklist'
        ORDER BY priority DESC, sort
        """)
    List<IpWhitelist> selectBlacklist();

    /**
     * 根据ID查询
     */
    @Select("""
        SELECT id, rule_type, rule_name, ip_address, ip_range_start, ip_range_end, cidr_mask,
               description, is_enabled, effective_start, effective_end,
               restrict_by_role, restrict_by_user, restrict_by_dept,
               role_ids, user_ids, dept_ids,
               priority, fail_count, fail_duration, sort,
               tenant_id, create_by, create_time, update_by, update_time, del_flag
        FROM sys_ip_whitelist
        WHERE id = #{id} AND del_flag = 0
        """)
    IpWhitelist selectById(@Param("id") Long id);

    /**
     * 逻辑删除
     */
    @Update("UPDATE sys_ip_whitelist SET del_flag = 1 WHERE id = #{id}")
    int deleteById(@Param("id") Long id);

    /**
     * 增加失败次数
     */
    @Update("UPDATE sys_ip_whitelist SET fail_count = fail_count + 1 WHERE id = #{id}")
    int incrementFailCount(@Param("id") Long id);

    /**
     * 重置失败次数
     */
    @Update("UPDATE sys_ip_whitelist SET fail_count = 0 WHERE id = #{id}")
    int resetFailCount(@Param("id") Long id);
}
