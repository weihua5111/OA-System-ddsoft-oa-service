package org.flowengine.infrastructure.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.infrastructure.im.po.ImMonitoringOperationPO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * IM监控操作 Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface ImMonitoringOperationMapper extends BaseMapper<ImMonitoringOperationPO> {

    /**
     * 根据用户ID查询监控列表
     * <p>
     * 20261017-chenweihua：原来这四个自定义方法既没有 XML 也没有注解，
     * MyBatis 找不到对应语句，一旦被调用就是 BindingException，
     * 等于整条持久化链路从未真正跑通过。这里按 PO 的驼峰↔下划线映射补齐实现，
     * 与 ImMessageFavoriteMapper 一致用注解，不额外引入 XML。
     */
    @Select("""
            SELECT id, user_id AS userId, target_user_id AS targetUserId,
                   target_user_name AS targetUserName, target_user_avatar AS targetUserAvatar,
                   status, create_time AS createTime, expire_time AS expireTime, remark
            FROM im_monitoring_operation
            WHERE user_id = #{userId}
            ORDER BY create_time DESC
            """)
    List<ImMonitoringOperationPO> selectByUserId(@Param("userId") String userId);

    /**
     * 查询监控关系是否存在
     */
    @Select("""
            SELECT COUNT(1) FROM im_monitoring_operation
            WHERE user_id = #{userId} AND target_user_id = #{targetUserId}
            """)
    int countByUserIdAndTargetUserId(@Param("userId") String userId, @Param("targetUserId") String targetUserId);

    /**
     * 删除监控关系
     */
    @Delete("""
            DELETE FROM im_monitoring_operation
            WHERE user_id = #{userId} AND target_user_id = #{targetUserId}
            """)
    int deleteByUserIdAndTargetUserId(@Param("userId") String userId, @Param("targetUserId") String targetUserId);

    /**
     * 清理过期监控记录
     * <p>
     * expire_time 为空表示长期有效，必须排除掉，否则清理任务会把所有关系一次删光。
     */
    @Delete("""
            DELETE FROM im_monitoring_operation
            WHERE expire_time IS NOT NULL AND expire_time < #{expireTime}
            """)
    int deleteExpiredMonitors(@Param("expireTime") LocalDateTime expireTime);
}
