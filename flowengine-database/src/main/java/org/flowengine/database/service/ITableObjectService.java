package org.flowengine.database.service;

import org.flowengine.database.domain.dto.ColumnDefineDTO;
import org.flowengine.database.domain.dto.ForeignKeyDTO;
import org.flowengine.database.domain.dto.IndexDefineDTO;
import org.flowengine.database.domain.dto.TableDefineDTO;

import java.util.List;

/**
 * 20261013-chenweihua: 表对象（表结构）管理服务。
 *
 * <p><b>本模块是单模块扁平结构</b>（{@code org.flowengine.database.service}），
 * 不套 DDD 四层 —— 见总纲事实 #1。</p>
 *
 * <h2>🔴 所有实现方法都必须遵守的三条硬约束</h2>
 * <ol>
 *   <li><b>方法第一行</b>调用 {@code DynamicTableGuard.assertNotDynamicFormTable}，
 *       拦下对动态表单物理表的结构操作</li>
 *   <li>全部标识符走 {@code IdentifierValidator}，类型走
 *       {@code IdentifierValidator.validateDataType}</li>
 *   <li>改列类型前必须跑 {@code ColumnTypeChangeMatrix} 的存量兼容性检查</li>
 * </ol>
 *
 * @author chenweihua
 */
public interface ITableObjectService {

    /**
     * 🔴 20261013-chenweihua: 确认当前操作没有被动态表单表保护规则拦截。
     *
     * <p>抽成接口方法而不是让每个实现各自调用，是为了让「保护是否生效」
     * 有一条<b>可单测的公开契约</b>：测试直接调它验证双向放行/拦截，
     * 而不用去猜每个结构操作内部有没有漏掉断言。</p>
     *
     * @param tableName 目标表名
     * @throws org.flowengine.common.core.exception.ServiceException 该表受保护
     */
    void assertStructureChangeAllowed(String tableName);

    /** 建表 */
    void createTable(Long connectionId, TableDefineDTO dto, String operator);

    /**
     * 改表结构。
     *
     * <p>语义：{@code dto.getColumns()} 里列出的列会被新增或修改，
     * <b>未列出的列保持不动</b>（不做删列 —— 删列必须走独立的删列接口，
     * 因为它不可逆，必须有独立的二次确认）。</p>
     */
    void alterTable(Long connectionId, String tableName, TableDefineDTO dto, String operator);

    /** 删表（需二次确认 + 表内有数据时二次校验） */
    void dropTable(Long connectionId, String tableName, boolean confirm, String operator);

    /** 清空数据 */
    void truncateTable(Long connectionId, String tableName, boolean confirm, String operator);

    /** 重命名表 */
    void renameTable(Long connectionId, String tableName, String newName, String operator);

    /** 加列 */
    void addColumn(Long connectionId, String tableName, ColumnDefineDTO dto, String operator);

    /** 改列（含改类型，会跑存量兼容性检查） */
    void modifyColumn(Long connectionId, String tableName, String columnName,
                       ColumnDefineDTO dto, String operator);

    /** 删列 */
    void dropColumn(Long connectionId, String tableName, String columnName,
                    boolean confirm, String operator);

    /** 建索引 */
    void createIndex(Long connectionId, IndexDefineDTO dto, String operator);

    /** 删索引 */
    void dropIndex(Long connectionId, String tableName, String indexName, String operator);

    /** 建外键 */
    void createForeignKey(Long connectionId, ForeignKeyDTO dto, String operator);

    /** 删外键 */
    void dropForeignKey(Long connectionId, String tableName, String constraintName, String operator);

    /**
     * 生成建表 DDL 文本（供前端预览，不执行）。
     *
     * @param connectionId 连接ID
     * @param tableName表名
     * @param schema      schema
     * @return CREATE TABLE 语句文本
     */
    List<String> previewCreateTableSql(Long connectionId, String tableName, String schema);
}