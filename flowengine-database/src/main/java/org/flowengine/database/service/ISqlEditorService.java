package org.flowengine.database.service;

import com.baomidou.mybatisplus.spring.service.IService;
import org.flowengine.database.domain.bo.SqlExecuteBo;
import org.flowengine.database.domain.entity.SqlExecuteLog;
import org.flowengine.database.domain.vo.ColumnInfoVo;
import org.flowengine.database.domain.vo.SqlResultVo;
import org.flowengine.database.domain.vo.TableInfoVo;

import java.util.List;

/**
 * SQL编辑器服务接口
 *
 * @author 陈伟华
 */
public interface ISqlEditorService extends IService<SqlExecuteLog> {

    // ==================== 连接与元数据 ====================

    /**
     * 获取所有数据库
     *
     * @param connectionId 连接ID
     * @return 数据库列表
     */
    List<String> getDatabases(Long connectionId);

    /**
     * 获取所有Schema
     *
     * @param connectionId 连接ID
     * @return Schema列表
     */
    List<String> getSchemas(Long connectionId);

    /**
     * 获取所有表
     *
     * @param connectionId 连接ID
     * @param schema      Schema名称
     * @return 表列表
     */
    List<TableInfoVo> getTables(Long connectionId, String schema);

    /**
     * 获取表字段信息
     *
     * @param connectionId 连接ID
     * @param schema      Schema名称
     * @param tableName   表名称
     * @return 字段列表
     */
    List<ColumnInfoVo> getColumns(Long connectionId, String schema, String tableName);

    /**
     * 获取表索引信息
     *
     * @param connectionId 连接ID
     * @param schema      Schema名称
     * @param tableName   表名称
     * @return 索引信息列表
     */
    List<Object> getIndexes(Long connectionId, String schema, String tableName);

    /**
     * 获取建表DDL
     *
     * @param connectionId 连接ID
     * @param schema      Schema名称
     * @param tableName   表名称
     * @return DDL语句
     */
    String getTableDDL(Long connectionId, String schema, String tableName);

    // ==================== SQL执行 ====================

    /**
     * 执行SQL
     *
     * @param bo SQL执行参数
     * @param userId   用户ID
     * @param userName 用户名称
     * @param ipAddress IP地址
     * @return 执行结果
     */
    SqlResultVo executeSql(SqlExecuteBo bo, Long userId, String userName, String ipAddress);

    /**
     * 执行查询
     *
     * @param connectionId 连接ID
     * @param sql          SQL语句
     * @param maxRows      最大返回行数
     * @param userId       用户ID
     * @param userName     用户名称
     * @param ipAddress    IP地址
     * @return 查询结果
     */
    SqlResultVo executeQuery(Long connectionId, String sql, int maxRows,
                             Long userId, String userName, String ipAddress);

    /**
     * 分页流式执行查询（20261013-chenweihua 新增）
     *
     * <p>与 {@link #executeQuery} 的区别：只把当前页的行读进内存，
     * 配合驱动 {@code setMaxRows} 保护服务端内存。</p>
     *
     * @param connectionId  连接ID
     * @param sql           SQL语句
     * @param pageNum       页码，从1开始；null或≤0 视为 1
     * @param pageSize      每页条数；null 取 100，上限 1000
     * @param timeoutSeconds 超时秒数；null 时取连接配置，再默认 30
     * @param userId        用户ID
     * @param userName      用户名称
     * @param ipAddress     IP地址
     * @return 查询结果（含 total/truncated/truncatedRows）
     */
    SqlResultVo executeQueryPaged(Long connectionId, String sql, Integer pageNum, Integer pageSize,
                                  Integer timeoutSeconds,
                                  Long userId, String userName, String ipAddress);

    /**
     * 执行更新
     *
     * @param connectionId 连接ID
     * @param sql          SQL语句
     * @param userId       用户ID
     * @param userName     用户名称
     * @param ipAddress    IP地址
     * @return 更新结果
     */
    SqlResultVo executeUpdate(Long connectionId, String sql,
                               Long userId, String userName, String ipAddress);

    /**
     * 执行EXPLAIN
     *
     * @param connectionId 连接ID
     * @param sql          SQL语句
     * @return 执行计划
     */
    SqlResultVo executeExplain(Long connectionId, String sql);

    /**
     * 格式化SQL
     *
     * @param sql SQL语句
     * @return 格式化后的SQL
     */
    String formatSql(String sql);

    // ==================== 历史记录 ====================

    /**
     * 获取SQL执行历史
     *
     * @param connectionId 连接ID
     * @param limit        限制条数
     * @return 历史记录列表
     */
    List<SqlExecuteLog> getHistory(Long connectionId, Integer limit);

    /**
     * 获取用户执行历史
     *
     * @param userId 用户ID
     * @param limit  限制条数
     * @return 历史记录列表
     */
    List<SqlExecuteLog> getHistoryByUser(Long userId, Integer limit);

    /**
     * 获取最近的执行记录
     *
     * @param limit 限制条数
     * @return 历史记录列表
     */
    List<SqlExecuteLog> getRecentHistory(Integer limit);
}
