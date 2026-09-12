package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.im.domain.model.entity.ImMailCompose;

import java.util.List;

/**
 * IM 邮件草稿/发送记录 Mapper（对齐 im_mail_compose 实表）
 */
@Mapper
public interface ImMailComposeMapper extends BaseMapper<ImMailCompose> {

    @Select("""
            SELECT id, mail_id, sender_id, sender_name, receiver_id, receiver_name, receiver_ids,
                   status, read_status, send_time, create_by, create_time, update_by, update_time,
                   CASE WHEN del_flag ~ '^[0-9]+$' THEN del_flag::int ELSE 0 END AS del_flag,
                   remark
            FROM im_mail_compose
            WHERE id = #{id} AND del_flag = '0'
            """)
    ImMailCompose selectComposeById(@Param("id") Long id);

    @Select("""
            SELECT id, mail_id, sender_id, sender_name, receiver_id, receiver_name, receiver_ids,
                   status, read_status, send_time, create_by, create_time, update_by, update_time,
                   CASE WHEN del_flag ~ '^[0-9]+$' THEN del_flag::int ELSE 0 END AS del_flag,
                   remark
            FROM im_mail_compose
            WHERE sender_id = #{senderId} AND del_flag = '0'
            ORDER BY create_time DESC
            """)
    List<ImMailCompose> selectBySenderId(@Param("senderId") Long senderId);

    @Select("""
            SELECT id, mail_id, sender_id, sender_name, receiver_id, receiver_name, receiver_ids,
                   status, read_status, send_time, create_by, create_time, update_by, update_time,
                   CASE WHEN del_flag ~ '^[0-9]+$' THEN del_flag::int ELSE 0 END AS del_flag,
                   remark
            FROM im_mail_compose
            WHERE sender_id = #{senderId} AND status = #{status} AND del_flag = '0'
            ORDER BY create_time DESC
            """)
    List<ImMailCompose> selectBySenderAndStatus(@Param("senderId") Long senderId, @Param("status") String status);

    @Insert("""
            INSERT INTO im_mail_compose (mail_id, sender_id, sender_name, receiver_id, receiver_name, receiver_ids,
                                        status, read_status, send_time, del_flag, create_by, create_time, update_by, update_time, remark)
            VALUES (#{mailId}, #{senderId}, #{senderName}, #{receiverId}, #{receiverName}, #{receiverIds},
                    COALESCE(#{status}, '0'), COALESCE(#{readStatus}, '0'), #{sendTime}, '0',
                    #{createBy}, COALESCE(#{createTime}, NOW()), #{updateBy}, COALESCE(#{updateTime}, NOW()), #{remark})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertCompose(ImMailCompose compose);

    @Update("""
            UPDATE im_mail_compose SET mail_id = #{mailId}, sender_name = #{senderName},
                   receiver_id = #{receiverId}, receiver_name = #{receiverName}, receiver_ids = #{receiverIds},
                   status = #{status}, read_status = #{readStatus}, send_time = #{sendTime},
                   update_by = #{updateBy}, update_time = NOW(), remark = #{remark}
            WHERE id = #{id} AND del_flag = '0'
            """)
    int updateCompose(ImMailCompose compose);

    @Update("UPDATE im_mail_compose SET del_flag = '1', update_time = NOW() WHERE id = #{id}")
    int softDeleteById(@Param("id") Long id);
}
