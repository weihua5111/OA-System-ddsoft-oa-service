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
                   title, overview,
                   create_by, create_time, update_by, update_time,
                   del_flag,
                   remark
            FROM im_mailbox
            WHERE id = #{id} AND del_flag = '0'
            """)
    ImMailbox selectMailboxById(@Param("id") Long id);

    @Select("""
            SELECT id, mail_id, receiver_id, receiver_name, receiver_avatar, read_status, read_time,
                   title, overview,
                   create_by, create_time, update_by, update_time,
                   del_flag,
                   remark
            FROM im_mailbox
            WHERE mail_id = #{mailId} AND del_flag = '0'
            ORDER BY create_time DESC
            """)
    List<ImMailbox> selectByMailId(@Param("mailId") Long mailId);

    /**
     * 判断某用户是否为该邮件的收件人，<b>不过滤 del_flag</b>。
     * <p>
     * 20261017-chenweihua：授权判据与可见性状态必须解耦。
     * 「我是不是收件人」是这封邮件的固有事实；「我是否把它从收件箱删了」是用户自己的操作。
     * 若授权走带 del_flag='0' 的 selectByMailId，就会出现：
     * <ul>
     *   <li>收件人删一次自己的副本 → 永久失去阅读权，且没有任何恢复入口；</li>
     *   <li>发件人删一次邮件 → 连带软删全体收件箱行 → 所有收件人集体失去阅读权。</li>
     * </ul>
     * 只查存在性、不取列表，避免为一个布尔判断把整封邮件的所有收件箱行拉回来。
     */
    @Select("SELECT COUNT(1) FROM im_mailbox WHERE mail_id = #{mailId} AND receiver_id = #{receiverId}")
    long countReceiverRegardlessOfDeleted(@Param("mailId") Long mailId, @Param("receiverId") Long receiverId);

    @Select("""
            SELECT id, mail_id, receiver_id, receiver_name, receiver_avatar, read_status, read_time,
                   title, overview,
                   create_by, create_time, update_by, update_time,
                   del_flag,
                   remark
            FROM im_mailbox
            WHERE receiver_id = #{receiverId} AND del_flag = '0'
            ORDER BY create_time DESC
            """)
    List<ImMailbox> selectByReceiverId(@Param("receiverId") Long receiverId);

    @Select("""
            SELECT id, mail_id, receiver_id, receiver_name, receiver_avatar, read_status, read_time,
                   title, overview,
                   create_by, create_time, update_by, update_time,
                   del_flag,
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
                                    read_status, read_time, title, overview,
                                    del_flag, create_by, create_time, update_by, update_time, remark)
            VALUES (#{mailId}, #{receiverId}, #{receiverName}, #{receiverAvatar},
                    COALESCE(#{readStatus}, '0'), #{readTime}, #{title}, #{overview},
                    '0', #{createBy},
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
