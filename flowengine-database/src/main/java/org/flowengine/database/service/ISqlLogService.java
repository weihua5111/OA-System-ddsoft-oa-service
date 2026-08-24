package org.flowengine.database.service;

import com.baomidou.mybatisplus.spring.service.IService;
import org.flowengine.database.domain.entity.SqlExecuteLog;

import java.util.List;

/**
 * SQL执行日志服务接口
 *
 * @author 陈伟华
 */
public interface ISqlLogService extends IService<SqlExecuteLog> {

    /**
     * 保存执行日志
     *
     * @param log 执行日志
     * @return 是否成功
     */
    boolean saveLog(SqlExecuteLog log);

    /**
     * 根据连接ID查询日志
     *
     * @param connectionId 连接ID
     * @param limit        限制条数
     * @return 日志列表
     */
    List<SqlExecuteLog> getByConnectionId(Long connectionId, Integer limit);

    /**
     * 根据用户ID查询日志
     *
     * @param userId 用户ID
     * @param limit  限制条数
     * @return 日志列表
     */
    List<SqlExecuteLog> getByUserId(Long userId, Integer limit);

    /**
     * 获取最近的执行记录
     *
     * @param limit 限制条数
     * @return 日志列表
     */
    List<SqlExecuteLog> getRecent(Integer limit);

    /**
     * 获取失败的执行记录
     *
     * @param limit 限制条数
     * @return 日志列表
     */
    List<SqlExecuteLog> getFailed(Integer limit);

    /**
     * 统计连接执行次数
     *
     * @param connectionId 连接ID
     * @param days         天数
     * @return 执行次数
     */
    Long countByConnectionId(Long connectionId, Integer days);

    /**
     * 清理过期日志
     *
     * @param connectionId 连接ID（可选，为空则清理所有连接）
     * @param days         保留天数
     * @return 删除条数
     */
    int cleanExpired(Long connectionId, Integer days);
}
