package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.im.domain.model.aggregate.ImGroupInvite;
import org.flowengine.im.infrastructure.persistence.po.ImGroupInvitePO;

/**
 * IM 群邀请链接 Mapper
 *
 * <p>20261206-chenweihua：表 im_group_invite 由租户拦截器统一补 tenant_id 条件，
 * 这里的 SQL 不再手写租户过滤，避免与拦截器叠加出重复谓词。</p>
 */
@Mapper
public interface ImGroupInviteMapper extends BaseMapper<ImGroupInvitePO> {

    /** 按 token 精确查询（token 有唯一索引，最多一行） */
    @Select("SELECT * FROM im_group_invite WHERE token = #{token} LIMIT 1")
    ImGroupInvite selectByToken(@Param("token") String token);

    /**
     * 群当前有效邀请：未过期且未用尽，取最新一条。
     * 用 now() 而不是在应用层比较，避免多实例服务器时钟偏差导致过期判定不一致。
     */
    @Select("SELECT * FROM im_group_invite "
            + "WHERE group_id = #{groupId} AND expire_time > now() "
            + "AND (max_uses <= 0 OR used_count < max_uses) "
            + "ORDER BY create_time DESC LIMIT 1")
    ImGroupInvite selectActiveByGroupId(@Param("groupId") String groupId);

    /**
     * 使用次数原子加一。
     * WHERE 里带上限条件，并发下只有前 N 个请求能更新成功，其余返回 0。
     */
    @Update("UPDATE im_group_invite SET used_count = used_count + 1 "
            + "WHERE id = #{id} AND (max_uses <= 0 OR used_count < max_uses)")
    int increaseUsedCount(@Param("id") String id);
}
