package org.flowengine.notice.domain.repository.sys;

import org.flowengine.notice.domain.model.entity.SysNoticeOptions;

import java.util.List;

/**
 * 用户消息选项（SysNoticeOptions）仓储接口
 * <p>
 * DDD 端口：定义用户消息设置配置的持久化语义，不暴露 MyBatis/PO 细节。
 * 实现位于 flowengine-notice-infrastructure 层的 {@code SysOptionsRepositoryImpl}。
 *
 * <p>设计取舍：{@link #insert} / {@link #updateById} / {@link #deleteById} 返回
 * {@code boolean} 而非 {@code void}，与 MyBatis {@code int rowsAffected > 0} 语义
 * 对齐，便于应用层直接判成功/失败（避免调用方再做空判断）。
 *
 * @author 陈伟华 Team
 * @date 2026-04-13
 * @modified 2026-09-04 陈伟华 新增 selectList/selectById，insert/updateById/deleteById 改为 boolean，承接 R4 整改（notice 域 8 处反向依赖清零）
 */
public interface SysOptionsRepository {

    /**
     * 根据用户ID和选项类型查询用户选项列表
     */
    List<SysNoticeOptions> findList(String userId, String optionType);

    /**
     * 根据用户ID和选项类型删除用户选项
     */
    void deleteByUserId(String userId, String optionType);

    /**
     * 从模块初始化用户选项
     */
    void initFromModule(String userId, String optionType, String user);

    /**
     * 插入用户选项
     *
     * @return 是否成功（受影响行数 > 0）
     */
    boolean insert(SysNoticeOptions options);

    /**
     * 更新用户选项
     *
     * @return 是否成功（受影响行数 > 0）
     */
    boolean updateById(SysNoticeOptions options);

    /**
     * 删除用户选项
     *
     * @return 是否成功（受影响行数 > 0）
     */
    boolean deleteById(String id);

    /**
     * 查询全部用户选项（不分页）
     */
    List<SysNoticeOptions> selectList();

    /**
     * 根据主键查询
     *
     * @return 实体，未找到返回 {@code null}
     */
    SysNoticeOptions selectById(String id);
}