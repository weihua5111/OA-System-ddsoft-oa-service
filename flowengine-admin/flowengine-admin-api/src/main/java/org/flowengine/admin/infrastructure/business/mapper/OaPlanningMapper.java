package org.flowengine.admin.infrastructure.business.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Map;

/**
 * OA流程计划 Mapper（sys_oa_planning）
 * 承载 flow-setting.vue / demo-mode.vue 的时间/文件/用户存储计划
 * content 列存整条计划 JSON 文本；planning_type: time|file|user
 *
 * @author ChenWeihua
 */
@Mapper
public interface OaPlanningMapper {

    /** 按类型查询全部计划（del_flag='0' 未删除） */
    @Select("SELECT id, planning_type AS planningType, content FROM sys_oa_planning WHERE del_flag = '0' AND planning_type = #{planningType} ORDER BY id")
    List<Map<String, Object>> selectByType(@Param("planningType") String planningType);

    /** 按ID查询单条计划 */
    @Select("SELECT id, planning_type AS planningType, content FROM sys_oa_planning WHERE id = #{id} AND del_flag = '0'")
    Map<String, Object> selectById(@Param("id") Long id);

    /** 新增计划（数据库自增ID），返回影响行数 */
    @Insert("INSERT INTO sys_oa_planning (planning_type, content, create_time, update_time, del_flag) VALUES (#{planningType}, #{content}, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, '0')")
    int insert(@Param("planningType") String planningType, @Param("content") String content);

    /** 更新计划内容，返回影响行数 */
    @Update("UPDATE sys_oa_planning SET content = #{content}, update_time = CURRENT_TIMESTAMP WHERE id = #{id} AND del_flag = '0'")
    int updateContent(@Param("id") Long id, @Param("content") String content);

    /** 逻辑删除计划，返回影响行数 */
    @Update("UPDATE sys_oa_planning SET del_flag = '1', update_time = CURRENT_TIMESTAMP WHERE id = #{id} AND del_flag = '0'")
    int logicDelete(@Param("id") Long id);
}