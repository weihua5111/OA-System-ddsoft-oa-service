package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.im.domain.model.entity.ImMailbox;

import java.util.List;

/**
 * IM 收件箱 Mapper（对齐 im_mailbox 实表）
 */
@Mapper
public interface ImMailboxMapper extends BaseMapper<ImMailbox> {

    @Select("""
            SELECT id, mail_id, receiver_id, receiver_name, receiver_avatar, read_status, read_time,
                   create_by, create_time, update_by, update_time,
                   CASE WHEN del_flag ~ '^[0-9]+$' THEN del_flag::int ELSE 0 END AS del_flag,
                   remark
            FROM im_mailbox
            WHERE id = #{id} AND del_flag = '0'
            """)
    ImMailbox selectMailboxById(@Param("id") Long id);

    @Select("""
            SELECT id, mail_id, receiver_id, receiver_name, receiver_avatar, read_status, read_time,
                   create_by, create_time, update_by, update_time,
                   CASE WHEN del_flag ~ '^[0-9]+$' THEN del_flag::int ELSE 0 END AS del_flag,
                   remark
            FROM im_mailbox
            WHERE mail_id = #{mailId} AND del_flag = '0'
            ORDER BY create_time DESC
            """)
    List<ImMailbox> selectByMailId(@Param("mailId") Long mailId);

    @Select("""
            SELECT id, mail_id, receiver_id, receiver_name, receiver_avatar, read_status, read_time,
                   create_by, create_time, update_by, update_time,
                   CASE WHEN del_flag ~ '^[0-9]+$' THEN del_flag::int ELSE 0 END AS del_flag,
                   remark
            FROM im_mailbox
            WHERE receiver_id = #{receiverId} AND del_flag = '0'
            ORDER BY create_time DESC
            """)
    List<ImMailbox> selectByReceiverId(@Param("receiverId") Long receiverId);

    @Select("""
            SELECT id, mail_id, receiver_id, receiver_name, receiver_avatar, read_status, read_time,
                   create_by, create_time, update_by, update_time,
                   CASE WHEN del_flag ~ '^[0-9]+$' THEN del_flag::int ELSE 0 END AS del_flag,
                   remark
            FROM im_mailbox
            WHERE receiver_id = #{receiverId} AND read_status = #{readStatus} AND del_flag = '0'
            ORDER BY create_time DESC
            """)
    List<ImMailbox> selectByReceiverAndRead(@Param("receiverId") Long receiverId,
                                            @Param("readStatus") String readStatus);

    @Select("SELECT COUNT(*) FROM im_mailbox WHERE receiver_id = #{receiverId} AND read_status = '0' AND del_flag = '0'")
    long countUnread(@Param("receiverId") Long receiverId);

    @Insert("""
            INSERT INTO im_mailbox (mail_id, receiver_id, receiver_name, receiver_avatar,
                                    read_status, read_time, del_flag, create_by, create_time, update_by, update_time, remark)
            VALUES (#{mailId}, #{receiverId}, #{receiverName}, #{receiverAvatar},
                    COALESCE(#{readStatus}, '0'), #{readTime}, '0', #{createBy},
                    COALESCE(#{createTime}, NOW()), #{updateBy}, COALESCE(#{updateTime}, NOW()), #{remark})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertMailbox(ImMailbox mailbox);

    @Update("""
            UPDATE im_mailbox SET receiver_name = #{receiverName}, receiver_avatar = #{receiverAvatar},
                   read_status = #{readStatus}, read_time = #{readTime},
                   update_by = #{updateBy}, update_time = NOW(), remark = #{remark}
            WHERE id = #{id} AND del_flag = '0'
            """)
    int updateMailbox(ImMailbox mailbox);

    @Update("UPDATE im_mailbox SET del_flag = '1', update_time = NOW() WHERE id = #{id}")
    int softDeleteById(@Param("id") Long id);

    @Update("UPDATE im_mailbox SET del_flag = '1', update_time = NOW() WHERE mail_id = #{mailId}")
    int softDeleteByMailId(@Param("mailId") Long mailId);
}
