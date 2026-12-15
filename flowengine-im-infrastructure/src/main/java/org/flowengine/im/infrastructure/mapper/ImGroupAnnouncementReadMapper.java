package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.im.domain.model.entity.ImGroupAnnouncementRead;
import org.flowengine.im.infrastructure.persistence.po.ImGroupAnnouncementReadPO;
import org.flowengine.im.infrastructure.persistence.po.ImGroupAnnouncementReadCountPO;

import java.util.List;

/**
 * 群公告已读记录Mapper。
 *
 */
@Mapper
public interface ImGroupAnnouncementReadMapper extends BaseMapper<ImGroupAnnouncementReadPO> {

    /**
     * 幂等插入：依赖 (announcement_id, user_id) 唯一约束，并发重复提交时 ON CONFLICT 直接跳过，
     * 不抛异常也不覆盖首次已读时间。
     */
    @Insert("""
            INSERT INTO im_group_announcement_read (id, announcement_id, group_id, user_id, read_time, tenant_id)
            VALUES (#{id}, #{announcementId}, #{groupId}, #{userId}, now(), #{tenantId})
            ON CONFLICT (announcement_id, user_id) DO NOTHING
            """)
    int insertIgnore(@Param("id") String id,
                     @Param("announcementId") String announcementId,
                     @Param("groupId") String groupId,
                     @Param("userId") String userId,
                     @Param("tenantId") String tenantId);

    /**
     * 按群聚合每个公告的已读人数（一次查询，避免逐公告 COUNT 的 N+1）。
     */
    @Select("""
            SELECT announcement_id AS "announcementId", COUNT(DISTINCT user_id) AS "readCount"
            FROM im_group_announcement_read
            WHERE group_id = #{groupId}
            GROUP BY announcement_id
            """)
    List<ImGroupAnnouncementReadCountPO> countReadByGroupId(@Param("groupId") String groupId);
}
