package org.flowengine.notice.domain.repository.sys;

import org.flowengine.notice.domain.model.entity.SysNoticeOptions;

import java.util.List;

/**
 * 用户消息选项（SysNoticeOptions）仓储接口
 * 定义用户消息设置配置的持久化操作
 *
 * @author 陈伟华 Team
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
     */
    void insert(SysNoticeOptions options);

    /**
     * 更新用户选项
     */
    void updateById(SysNoticeOptions options);

    /**
     * 删除用户选项
     */
    void deleteById(String id);
}
