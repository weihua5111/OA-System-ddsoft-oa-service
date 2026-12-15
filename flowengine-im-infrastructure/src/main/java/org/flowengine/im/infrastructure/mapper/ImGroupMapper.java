package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.im.domain.model.aggregate.ImGroup;
import org.flowengine.im.infrastructure.persistence.po.ImGroupPO;

import java.util.List;

/**
 * IM群组 Mapper
 *
 */
@Mapper
public interface ImGroupMapper extends BaseMapper<ImGroupPO> {

    List<ImGroup> selectByMemberUserId(Long userId);

    @Select("SELECT g.group_id, g.group_name, g.group_avatar, g.group_num, g.create_user, " +
            "u.nick_name AS create_user_name, u.avatar AS create_user_avatar, g.create_time, g.group_status, " +
            "g.app_list_json, g.apps, g.start, g.tenant_id, g.del_flag " +
            "FROM im_group g " +
            "INNER JOIN im_group_member gm ON g.group_id = gm.group_id " +
            "LEFT JOIN sys_user u ON g.create_user = u.user_id::text " +
            "WHERE gm.user_id = #{userId} " +
            "AND g.del_flag = 0 " +
            "AND gm.del_flag = '0' " +
            "ORDER BY g.create_time DESC")
    List<ImGroup> selectGroupsByUserId(@Param("userId") Long userId);

}
