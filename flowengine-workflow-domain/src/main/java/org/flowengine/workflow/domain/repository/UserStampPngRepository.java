package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.workflow.UserStampPng;

import java.util.List;

/**
 * 用户印章图片仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_user_stamp_png 表的读写，应用层通过此接口管理用户个人印章，不直接依赖 Mapper/PO。
 * <p>
 * <b>为什么不复用 {@link WorkflowStampRepository}</b>：后者落 fe_workflow_stamp（流程印章，
 * userId 为 Long），本端口落 fe_wf_user_stamp_png（用户印章，userId 为 String、图片地址列名为 stampUrl、
 * 无宽高列），两张表的列结构与语义都不同，混在一个接口里会让调用方误以为同源。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface UserStampPngRepository {

    /**
     * 按用户ID查询印章列表。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code UserStampPngMapper.selectListByUserId}。
     * <p>
     * <b>存量缺陷（不在本次迁移中修复）</b>：该 Mapper 方法既无 {@code @Select} 也无 XML 映射，
     * 运行时由 MyBatis 抛 BindingException。此处原样转发以保持行为等价。
     *
     * @param userId 用户ID
     * @return 印章列表；未命中返回空列表
     */
    List<UserStampPng> selectListByUserId(String userId);

    /**
     * 按主键查询印章。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code UserStampPngMapper.selectById}。
     * <p>
     * <b>存量缺陷（不在本次迁移中修复）</b>：该方法既无 {@code @Select} 也无 XML 映射。
     *
     * @param id 主键
     * @return 印章；无记录返回 null
     */
    UserStampPng selectById(Long id);

    /**
     * 按用户ID查询默认印章。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code UserStampPngMapper.selectDefaultByUserId}。
     * <p>
     * <b>存量缺陷（不在本次迁移中修复）</b>：该方法既无 {@code @Select} 也无 XML 映射。
     *
     * @param userId 用户ID
     * @return 默认印章；无记录返回 null
     */
    UserStampPng selectDefaultByUserId(String userId);

    /**
     * 清除用户的默认印章标志。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code UserStampPngMapper.clearDefaultByUserId}。
     * <p>
     * <b>存量缺陷（不在本次迁移中修复）</b>：该方法既无 {@code @Select/@Update} 也无 XML 映射。
     *
     * @param userId 用户ID
     * @return 受影响行数
     */
    int clearDefaultByUserId(String userId);

    /**
     * 将指定印章设为默认。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code UserStampPngMapper.setDefaultById}。
     * <p>
     * <b>存量缺陷（不在本次迁移中修复）</b>：该方法既无 {@code @Update} 也无 XML 映射。
     *
     * @param id 主键
     * @return 受影响行数
     */
    int setDefaultById(Long id);

    /**
     * 新增印章并返回带回填主键的实例。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 UserStampService 里的
     * {@code userStampPngMapper.insert(stamp); ... stamp.getId()}——
     * MyBatis-Plus ASSIGN_ID 把生成的主键回填到 PO 上，故返回实体供调用方直接取用。
     *
     * @param stamp 印章领域模型（id 允许为 null，由存储端生成）
     * @return 保存后的印章（含回填的主键 id）
     */
    UserStampPng insert(UserStampPng stamp);

    /**
     * 按主键更新印章（MyBatis-Plus updateById 语义：仅更新非 null 字段）。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 UserStampService.updateStamp 里的 {@code userStampPngMapper.updateById(stamp)}。
     * <p>
     * <b>存量缺陷（不在本次迁移中修复）</b>：Mapper 上另有一个三参重载
     * {@code updateById(id, stampName, isDefault)} 与本方法名相同但无 SQL 定义；
     * 原调用点传的是单个实体对象，Java 静态重载解析命中的是 MyBatis-Plus BaseMapper 的
     * {@code updateById(T entity)}，此处保持同一解析结果。
     *
     * @param stamp 印章领域模型（id 必须非空）
     * @return 受影响行数
     */
    int updateById(UserStampPng stamp);

    /**
     * 按主键 + 用户ID删除印章。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code UserStampPngMapper.deleteByIdAndUserId}。
     * <p>
     * <b>存量缺陷（不在本次迁移中修复）</b>：该方法既无 {@code @Delete} 也无 XML 映射。
     *
     * @param id     主键
     * @param userId 用户ID
     * @return 受影响行数
     */
    int deleteByIdAndUserId(Long id, String userId);
}
