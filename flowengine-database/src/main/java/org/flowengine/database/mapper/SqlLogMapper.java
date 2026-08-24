package org.flowengine.database.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.database.domain.entity.SqlExecuteLog;

import java.util.List;

/**
 * SQL执行日志Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface SqlLogMapper extends BaseMapper<SqlExecuteLog> {

    /**
     * 根据连接ID查询日志
     *
     * @param connectionId 连接ID
     * @param limit        限制条数
     * @return 日志列表
     */
    List<SqlExecuteLog> selectByConnectionId(@Param("connectionId") Long connectionId,
                                              @Param("limit") Integer limit);

    /**
     * 根据用户ID查询日志
     *
     * @param userId 用户ID
     * @param limit  限制条数
     * @return 日志列表
     */
    List<SqlExecuteLog> selectByUserId(@Param("userId") Long userId,
                                        @Param("limit") Integer limit);

    /**
     * 查询最近的执行记录
     *
     * @param limit 限制条数
     * @return 日志列表
     */
    List<SqlExecuteLog> selectRecent(@Param("limit") Integer limit);

    /**
     * 查询失败的执行记录
     *
     * @param limit 限制条数
     * @return 日志列表
     */
    List<SqlExecuteLog> selectFailed(@Param("limit") Integer limit);

    /**
     * 统计执行次数
     *
     * @param connectionId 连接ID
     * @param days         天数
     * @return 执行次数
     */
    Long countByConnectionIdAndDays(@Param("connectionId") Long connectionId,
                                    @Param("days") Integer days);

    /**
     * 清理过期日志
     *
     * @param connectionId 连接ID（可选，为空则清理所有连接）
     * @param days        保留天数
     * @return 删除条数
     */
    int deleteExpired(@Param("connectionId") Long connectionId, @Param("days") Integer days);
}
