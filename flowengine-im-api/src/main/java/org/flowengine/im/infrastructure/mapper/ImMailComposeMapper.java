package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.flowengine.im.domain.model.entity.ImMailCompose;

import java.util.List;

/**
 * IM邮件草稿/发送记录 Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface ImMailComposeMapper extends BaseMapper<ImMailCompose> {

    @Select("SELECT * FROM im_mail_compose WHERE sender_id = #{senderId} AND status = #{status} ORDER BY create_time DESC")
    List<ImMailCompose> selectBySenderAndStatus(@Param("senderId") Long senderId, @Param("status") String status);

    @Delete("DELETE FROM im_mail_compose WHERE id = #{id}")
    int deleteById(@Param("id") Long id);

    @Insert("INSERT INTO im_mail_compose (mail_id, sender_id, sender_name, receiver_id, status, send_time, create_time) " +
            "VALUES (#{mailId}, #{senderId}, #{senderName}, #{receiverId}, #{status}, #{sendTime}, NOW())")
    int insert(ImMailCompose compose);
}
