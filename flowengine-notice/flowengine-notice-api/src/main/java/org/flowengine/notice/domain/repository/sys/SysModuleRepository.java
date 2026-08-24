package org.flowengine.notice.domain.repository.sys;

import org.flowengine.notice.domain.model.entity.SysNoticeModule;

import java.util.List;

/**
 * 系统通知模块（SysNoticeModule）仓储接口
 * 定义消息模块配置的持久化操作
 *
 * @author 陈伟华 Team
 */
public interface SysModuleRepository {

    /**
     * 根据选项类型查询模块列表
     */
    List<SysNoticeModule> findList(String optionType);

    /**
     * 检查模块名称或编码是否存在
     */
    boolean isExists(String name, String code, String optionType);

    /**
     * 根据ID查询模块
     */
    SysNoticeModule findById(String id);

    /**
     * 插入模块
     */
    void insert(SysNoticeModule module);

    /**
     * 更新模块
     */
    void updateById(SysNoticeModule module);

    /**
     * 删除模块
     */
    void deleteById(String id);
}
