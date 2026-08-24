package org.flowengine.database.service;

import com.baomidou.mybatisplus.spring.service.IService;
import org.flowengine.database.domain.bo.ConnectionQueryBo;
import org.flowengine.database.domain.bo.TestConnectionBo;
import org.flowengine.database.domain.entity.DatabaseConnection;
import org.flowengine.database.domain.vo.DatabaseConnectionVo;
import org.flowengine.database.domain.vo.DatabaseInfoVo;
import org.flowengine.database.domain.vo.TestConnectionResultVo;

import java.util.List;
import java.util.Map;

/**
 * 数据库连接服务接口
 *
 * @author 陈伟华
 */
public interface IDatabaseConnService extends IService<DatabaseConnection> {

    /**
     * 获取连接列表
     *
     * @return 连接列表
     */
    List<DatabaseConnection> listConnections();

    /**
     * 分页查询连接列表
     *
     * @param queryBo 查询条件
     * @return 分页结果 { list: [], total: 0 }
     */
    Map<String, Object> pageConnections(ConnectionQueryBo queryBo);

    /**
     * 获取连接详情
     *
     * @param id 连接ID
     * @return 连接信息
     */
    DatabaseConnection getConnectionById(Long id);

    /**
     * 获取默认连接
     *
     * @return 默认连接
     */
    DatabaseConnection getDefaultConnection();

    /**
     * 获取启用的连接列表
     *
     * @return 连接列表
     */
    List<DatabaseConnection> listEnabledConnections();

    /**
     * 新增连接
     *
     * @param connection 连接信息
     * @param operator   操作人
     * @return 是否成功
     */
    boolean saveConnection(DatabaseConnection connection, String operator);

    /**
     * 更新连接
     *
     * @param connection 连接信息
     * @param operator   操作人
     * @return 是否成功
     */
    boolean updateConnection(DatabaseConnection connection, String operator);

    /**
     * 删除连接
     *
     * @param id 连接ID
     * @return 是否成功
     */
    boolean deleteConnection(Long id);

    /**
     * 批量删除连接
     *
     * @param ids 连接ID列表
     * @return 删除数量
     */
    int batchDeleteConnections(List<Long> ids);

    /**
     * 测试连接（通过ID）
     *
     * @param id 连接ID
     * @return 测试结果
     */
    boolean testConnection(Long id);

    /**
     * 测试连接（直接传入连接参数）
     *
     * @param connection 连接信息
     * @return 测试结果
     */
    boolean testConnection(DatabaseConnection connection);

    /**
     * 测试新建连接
     *
     * @param testBo 连接参数
     * @return 测试结果
     */
    TestConnectionResultVo testNewConnection(TestConnectionBo testBo);

    /**
     * 设为默认连接
     *
     * @param id 连接ID
     * @return 是否成功
     */
    boolean setDefaultConnection(Long id);

    /**
     * 更新连接状态
     *
     * @param id     连接ID
     * @param status 状态
     * @return 是否成功
     */
    boolean updateStatus(Long id, Integer status);

    /**
     * 获取连接数据库信息
     *
     * @param id 连接ID
     * @return 数据库信息
     */
    DatabaseInfoVo getDatabaseInfo(Long id);
}
