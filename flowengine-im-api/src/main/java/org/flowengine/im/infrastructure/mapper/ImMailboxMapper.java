package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Update;
import org.apache.ibatis.annotations.Param;
import org.flowengine.im.domain.model.entity.ImMailbox;

import java.util.List;

/**
 * IM邮箱 Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface ImMailboxMapper extends BaseMapper<ImMailbox> {

    @Select("SELECT * FROM im_mailbox WHERE receiver_id = #{receiverId} ORDER BY create_time DESC")
    List<ImMailbox> selectByReceiverId(@Param("receiverId") Long receiverId);

    @Select("SELECT * FROM im_mailbox WHERE receiver_id = #{receiverId} AND read_status = #{readStatus} ORDER BY create_time DESC")
    List<ImMailbox> selectByReceiverAndRead(@Param("receiverId") Long receiverId, @Param("readStatus") String readStatus);

    @Select("SELECT COUNT(*) FROM im_mailbox WHERE receiver_id = #{receiverId} AND read_status = '0'")
    int countUnread(@Param("receiverId") Long receiverId);

    @Update("UPDATE im_mailbox SET read_status = '1' WHERE id = #{id}")
    int markAsRead(@Param("id") Long id);

    @Delete("DELETE FROM im_mailbox WHERE id = #{id}")
    int deleteById(@Param("id") Long id);

    @Insert("INSERT INTO im_mailbox (mail_id, receiver_id, read_status, create_time) " +
            "VALUES (#{mailId}, #{receiverId}, #{readStatus}, NOW())")
    int insert(ImMailbox mailbox);
}
