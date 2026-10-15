package org.flowengine.workflow.domain.gateway;

import java.util.Map;

/**
 * 数据源连通性探测网关（domain 端口）。
 *
 * <p><b>为什么存在</b>：流程设计器允许配置「外部数据源」（MySQL / PostgreSQL / Oracle / SQL Server）
 * 作为表单数据来源，配置界面需要「测试连接」按钮实时反馈连通性与数据库版本。
 * 该动作必须用<b>待测配置本身</b>去建立一个临时 JDBC 连接——不能用应用上下文里的
 * 主数据源，否则测的就不是用户填的那套参数了。这决定了它无法走 Spring 的
 * {@code DataSource} 注入，只能直连；而直连代码不能留在 application 层（R4）。
 *
 * <p><b>返回值为什么用 {@code Map} 而非专用类型</b>：探测结果只有两个字段
 * （耗时 / 版本或错误信息），且是纯粹的「界面回显载荷」，不参与任何业务判断。
 * 由应用层组装其自身的响应 DTO，本端口只提供原料。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface DataSourceProbeGateway {

    /**
     * 用给定的连接参数尝试建立一次 JDBC 连接并读取数据库版本。
     *
     * <p><b>契约</b>：
     * <ol>
     *   <li><b>不抛异常</b>：驱动缺失、超时、认证失败等一律转成结果里的错误信息返回，
     *       因为「连不上」是本功能的正常输出之一，不是异常路径；</li>
     *   <li>连接必须在使用后关闭（内部 try-with-resources），不留悬挂会话；</li>
     *   <li>必须设置连接/登录超时，避免界面因网络不可达而长时间挂起。</li>
     * </ol>
     *
     * @param dbType       数据库类型（{@code mysql / postgresql / oracle / sqlserver} 等，大小写不敏感）
     * @param host         主机
     * @param port         端口
     * @param databaseName 库名
     * @param username     用户名
     * @param password     密码
     * @return 探测结果，key 为：
     *         {@code success}(Boolean)、{@code elapsedMs}(Long)、
     *         {@code databaseVersion}(String，成功时有值)、{@code errorMessage}(String，失败时有值)
     */
    Map<String, Object> probe(String dbType, String host, int port, String databaseName,
                              String username, String password);
}
