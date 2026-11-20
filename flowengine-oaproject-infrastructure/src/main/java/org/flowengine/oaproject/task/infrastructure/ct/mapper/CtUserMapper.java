package org.flowengine.oaproject.task.infrastructure.ct.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 20261116-chenweihua：ct 用户姓名只读查询（T0-06）
 * 跨域表访问收敛单一边界，仅 SELECT sys_user。别名小写下划线（PG 折叠口径）。
 */
@Mapper
public interface CtUserMapper {

    @Select("""
            <script>
            SELECT user_id, nick_name FROM sys_user
            WHERE del_flag = '0' AND user_id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<Map<String, Object>> selectNames(@Param("ids") Collection<Long> ids);
}