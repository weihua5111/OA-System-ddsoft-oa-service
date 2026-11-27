package org.flowengine.answer.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.answer.infrastructure.persistence.QaInvitePO;

/**
 * 邀请回答 Mapper。
 * 20261126-chenweihua：条件查询全走 LambdaQueryWrapper，无 XML；
 * insertIgnore 走 ON CONFLICT DO NOTHING——重复邀请幂等跳过，且以影响行数决定是否发通知（防并发双通知）。
 */
@Mapper
public interface QaInviteMapper extends BaseMapper<QaInvitePO> {

    @Insert("INSERT INTO qa_invite (id, question_id, inviter_id, invitee_id, status, del_flag, create_by, create_time) "
            + "VALUES (#{id}, #{questionId}, #{inviterId}, #{inviteeId}, #{status}, #{delFlag}, #{createBy}, #{createTime}) "
            + "ON CONFLICT DO NOTHING")
    int insertIgnore(QaInvitePO po);
}
