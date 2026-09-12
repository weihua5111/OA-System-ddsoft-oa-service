package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.im.domain.model.entity.ImMail;

import java.util.List;

/**
 * IM 邮件主表 Mapper（对齐 im_mail 实表）
 */
@Mapper
public interface ImMailMapper extends BaseMapper<ImMail> {

    @Select("""
            SELECT id, title, overview, content, sender_id, sender_name, sender_avatar,
                   status, create_by, create_time, update_by, update_time,
                   CASE WHEN del_flag ~ '^[0-9]+$' THEN del_flag::int ELSE 0 END AS del_flag,
                   remark
            FROM im_mail
            WHERE id = #{id} AND del_flag = '0'
            """)
    ImMail selectMailById(@Param("id") Long id);

    @Select("""
            SELECT id, title, overview, content, sender_id, sender_name, sender_avatar,
                   status, create_by, create_time, update_by, update_time,
                   CASE WHEN del_flag ~ '^[0-9]+$' THEN del_flag::int ELSE 0 END AS del_flag,
                   remark
            FROM im_mail
            WHERE sender_id = #{senderId} AND del_flag = '0'
            ORDER BY create_time DESC
            """)
    List<ImMail> selectBySenderId(@Param("senderId") Long senderId);

    @Select("""
            SELECT id, title, overview, content, sender_id, sender_name, sender_avatar,
                   status, create_by, create_time, update_by, update_time,
                   CASE WHEN del_flag ~ '^[0-9]+$' THEN del_flag::int ELSE 0 END AS del_flag,
                   remark
            FROM im_mail
            WHERE sender_id = #{senderId} AND status = #{status} AND del_flag = '0'
            ORDER BY create_time DESC
            """)
    List<ImMail> selectBySenderAndStatus(@Param("senderId") Long senderId, @Param("status") String status);

    @Insert("""
            INSERT INTO im_mail (title, overview, content, sender_id, sender_name, sender_avatar,
                                 status, del_flag, create_by, create_time, update_by, update_time, remark)
            VALUES (#{title}, #{overview}, #{content}, #{senderId}, #{senderName}, #{senderAvatar},
                    COALESCE(#{status}, '0'), '0', #{createBy}, COALESCE(#{createTime}, NOW()),
                    #{updateBy}, COALESCE(#{updateTime}, NOW()), #{remark})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertMail(ImMail mail);

    @Update("""
            UPDATE im_mail SET title = #{title}, overview = #{overview}, content = #{content},
                   sender_name = #{senderName}, sender_avatar = #{senderAvatar}, status = #{status},
                   update_by = #{updateBy}, update_time = NOW(), remark = #{remark}
            WHERE id = #{id} AND del_flag = '0'
            """)
    int updateMail(ImMail mail);

    @Update("UPDATE im_mail SET del_flag = '1', update_time = NOW() WHERE id = #{id}")
    int softDeleteById(@Param("id") Long id);
}
