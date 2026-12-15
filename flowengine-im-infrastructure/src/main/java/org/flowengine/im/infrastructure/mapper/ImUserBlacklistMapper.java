package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.im.domain.model.entity.ImUserBlacklist;
import org.flowengine.im.infrastructure.persistence.po.ImUserBlacklistPO;

/**
 * IM 用户黑名单Mapper。
 * 20261206-chenweihua
 */
@Mapper
public interface ImUserBlacklistMapper extends BaseMapper<ImUserBlacklistPO> {

    /**
     * 幂等插入：依赖 (user_id, blocked_user_id) 唯一约束，
     * 并发/重复拉黑时 ON CONFLICT 直接跳过，不抛异常也不刷新首次拉黑时间。
     */
    @Insert("""
            INSERT INTO im_user_blacklist (id, user_id, blocked_user_id, create_time, tenant_id)
            VALUES (#{id}, #{userId}, #{blockedUserId}, now(), #{tenantId})
            ON CONFLICT (user_id, blocked_user_id) DO NOTHING
            """)
    int insertIgnore(@Param("id") String id,
                     @Param("userId") String userId,
                     @Param("blockedUserId") String blockedUserId,
                     @Param("tenantId") String tenantId);
}
