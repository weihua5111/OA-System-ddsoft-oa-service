package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.im.domain.model.entity.ImMessageReport;
import org.flowengine.im.infrastructure.persistence.po.ImMessageReportPO;

/**
 * IM 消息举报Mapper。
 * 20261206-chenweihua
 */
@Mapper
public interface ImMessageReportMapper extends BaseMapper<ImMessageReportPO> {

    /**
     * 幂等插入：依赖 (msg_id, reporter_id) 唯一约束，
     * 重复举报同一条消息时 ON CONFLICT 跳过，返回 0 行用于提示「已举报过」。
     */
    @Insert("""
            INSERT INTO im_message_report
                (id, msg_id, session_id, reporter_id, target_user_id, reason, description, status, create_time, tenant_id)
            VALUES
                (#{id}, #{msgId}, #{sessionId}, #{reporterId}, #{targetUserId}, #{reason},
                 #{description}, #{status}, now(), #{tenantId})
            ON CONFLICT (msg_id, reporter_id) DO NOTHING
            """)
    int insertIgnore(@Param("id") String id,
                     @Param("msgId") String msgId,
                     @Param("sessionId") String sessionId,
                     @Param("reporterId") String reporterId,
                     @Param("targetUserId") String targetUserId,
                     @Param("reason") String reason,
                     @Param("description") String description,
                     @Param("status") Integer status,
                     @Param("tenantId") String tenantId);
}
