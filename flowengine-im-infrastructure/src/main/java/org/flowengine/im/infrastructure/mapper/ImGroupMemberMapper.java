package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.flowengine.im.domain.model.aggregate.ImGroupMember;
import org.flowengine.im.infrastructure.persistence.po.ImGroupMemberPO;

import java.time.LocalDateTime;

/**
 * IM群组成员 Mapper
 *
 * 
 * 注意：XML 中已定义 selectById, selectByGroupId, selectByGroupIdAndUserId, selectByUserId, existsInGroup, countByGroupId, quitGroup, updateMuteStatus
 */
@Mapper
public interface ImGroupMemberMapper extends BaseMapper<ImGroupMemberPO> {

    /**
     * 根据ID查询（使用 XML 定义）
     */
    ImGroupMember selectById(@Param("id") String id);

    /**
     * 根据群组ID查询成员列表（使用 XML 定义）
     */
    java.util.List<ImGroupMember> selectByGroupId(@Param("groupId") String groupId);

    /**
     * 根据群组ID和用户ID查询（使用 XML 定义）
     */
    ImGroupMember selectByGroupIdAndUserId(@Param("groupId") String groupId, @Param("userId") Long userId);

    /**
     * 根据用户ID查询成员列表（使用 XML 定义）
     */
    java.util.List<ImGroupMember> selectByUserId(@Param("userId") Long userId);

    /**
     * 检查用户是否在群组中（使用 XML 定义）
     */
    boolean existsInGroup(@Param("groupId") String groupId, @Param("userId") Long userId);

    /**
     * 统计群组成员数量（使用 XML 定义）
     */
    int countByGroupId(@Param("groupId") String groupId);

    /**
     * 退出群组（使用 XML 定义）
     */
    void quitGroup(@Param("groupId") String groupId, @Param("userId") Long userId);

    /**
     * 更新禁言状态（使用 XML 定义）
     */
    void updateMuteStatus(@Param("groupId") String groupId,
                         @Param("userId") Long userId,
                         @Param("muteEndTime") LocalDateTime muteEndTime);
}
