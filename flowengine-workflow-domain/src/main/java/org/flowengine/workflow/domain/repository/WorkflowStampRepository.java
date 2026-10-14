package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.workflow.WorkflowStamp;

import java.util.List;

/**
 * 印章仓储接口（DDD 端口）
 * <p>
 * 封装 fe_workflow_stamp 表的读写，应用层通过此接口管理印章，不直接依赖 Mapper/PO。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface WorkflowStampRepository {

    /**
     * 根据用户 ID 查询印章列表
     *
     * @param userId 用户 ID
     * @return 印章列表
     */
    List<WorkflowStamp> selectByUserId(Long userId);

    /**
     * 根据主键查询印章
     *
     * @param id 主键
     * @return 印章；无记录返回 null
     */
    WorkflowStamp selectById(Long id);

    /**
     * 查询用户的默认印章
     *
     * @param userId 用户 ID
     * @return 默认印章；无记录返回 null
     */
    WorkflowStamp selectDefaultByUserId(Long userId);

    /**
     * 清除用户的所有默认印章标志
     *
     * @param userId 用户 ID
     */
    void clearDefaultByUserId(Long userId);

    /**
     * 将指定印章设为默认
     *
     * @param id 主键
     * @return 受影响行数
     */
    int setDefault(Long id);

    /**
     * 新增印章
     *
     * @param stamp 印章领域模型
     * @return 受影响行数
     */
    int insert(WorkflowStamp stamp);

    /**
     * 根据主键更新印章
     *
     * @param stamp 印章领域模型
     * @return 受影响行数
     */
    int updateById(WorkflowStamp stamp);

    /**
     * 新增印章并返回带回填主键的实例。
     * <p>
     * 20261014-A0-2 第 6 批追加：等价替换原 WorkflowStampService.upload 里的
     * {@code stampMapper.insert(stamp); return stamp.getId();}——MyBatis-Plus ASSIGN_ID
     * 把生成的主键回填到 PO 上，但既有 {@link #insert(WorkflowStamp)} 只回传受影响行数，
     * 调用方拿不到主键，故单列一个返回实体的重载。SQL 语义与 {@link #insert(WorkflowStamp)} 完全一致。
     *
     * @param stamp 印章领域模型（id 允许为 null，由存储端生成）
     * @return 保存后的印章（含回填的主键 id）
     */
    WorkflowStamp insertAndReturn(WorkflowStamp stamp);
}
