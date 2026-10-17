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
                   title, overview,
                   status, read_status, send_time, create_by, create_time, update_by, update_time,
                   del_flag,
                   remark
            FROM im_mail_compose
            WHERE id = #{id} AND del_flag = '0'
            """)
    ImMailCompose selectComposeById(@Param("id") Long id);

    @Select("""
            SELECT id, mail_id, sender_id, sender_name, receiver_id, receiver_name, receiver_ids,
                   title, overview,
                   status, read_status, send_time, create_by, create_time, update_by, update_time,
                   del_flag,
                   remark
            FROM im_mail_compose
            WHERE sender_id = #{senderId} AND del_flag = '0'
            ORDER BY create_time DESC
            """)
    List<ImMailCompose> selectBySenderId(@Param("senderId") Long senderId);

    @Select("""
            SELECT id, mail_id, sender_id, sender_name, receiver_id, receiver_name, receiver_ids,
                   title, overview,
                   status, read_status, send_time, create_by, create_time, update_by, update_time,
                   del_flag,
                   remark
            FROM im_mail_compose
            WHERE sender_id = #{senderId} AND status = #{status} AND del_flag = '0'
            ORDER BY create_time DESC
            """)
    List<ImMailCompose> selectBySenderAndStatus(@Param("senderId") Long senderId, @Param("status") String status);

    /**
     * 20261017：receiver_id 改成条件列。
     * <p>im_mail_compose.receiver_id 是 NOT NULL，原来的写法把该列写死在列清单里，
     * 实体一旦不赋值就会插 NULL 违反约束（列默认值 0 只在「省略该列」时生效）；
     * 而群发（本就是多个收件人）和草稿（还没定收件人）天然就没有单一收件人。
     * 所以传 null 时让列落到表默认值 0，语义上也更诚实——
     * 不再由调用方拿「第一个收件人」或魔法值 0 去冒充唯一收件人。
     */
    @Insert("""
            <script>
            INSERT INTO im_mail_compose (mail_id, sender_id, sender_name,
                    <if test="receiverId != null">receiver_id,</if>
                    receiver_name, receiver_ids, title, overview,
                    status, read_status, send_time, del_flag,
                    create_by, create_time, update_by, update_time, remark)
            VALUES (#{mailId}, #{senderId}, #{senderName},
                    <if test="receiverId != null">#{receiverId},</if>
                    #{receiverName}, #{receiverIds}, #{title}, #{overview},
                    COALESCE(#{status}, '0'), COALESCE(#{readStatus}, '0'), #{sendTime}, '0',
                    #{createBy}, COALESCE(#{createTime}, NOW()), #{updateBy}, COALESCE(#{updateTime}, NOW()), #{remark})
            </script>
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertCompose(ImMailCompose compose);

    @Update("""
            <script>
            UPDATE im_mail_compose SET mail_id = #{mailId}, sender_name = #{senderName},
                   <if test="receiverId != null">receiver_id = #{receiverId},</if>
                   receiver_name = #{receiverName}, receiver_ids = #{receiverIds},
                   title = #{title}, overview = #{overview},
                   status = #{status}, read_status = #{readStatus}, send_time = #{sendTime},
                   update_by = #{updateBy}, update_time = NOW(), remark = #{remark}
            WHERE id = #{id} AND del_flag = '0'
            </script>
            """)
    int updateCompose(ImMailCompose compose);

    @Update("UPDATE im_mail_compose SET del_flag = '1', update_time = NOW() WHERE id = #{id}")
    int softDeleteById(@Param("id") Long id);
}
