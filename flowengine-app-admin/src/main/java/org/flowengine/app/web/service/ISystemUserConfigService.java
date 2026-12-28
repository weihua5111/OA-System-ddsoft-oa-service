package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.vo.SystemUserConfigVo;

import java.util.List;

/**
 * 用户配置服务接口
 *
 */
public interface ISystemUserConfigService {

    /**
     * 查询当前用户已保存的全部配置（仅白名单内 configType）
     *
     * @return 配置 VO 列表，不存在时返回空列表
     */
    List<SystemUserConfigVo> listByCurrentUser();

    /**
     * 获取当前用户指定类型的配置
     *
     * @param configType 配置类型（site/notification/im/workbench/float/contextmenu）
     * @return 配置 VO，不存在时返回 null
     */
    SystemUserConfigVo get(String configType);

    /**
     * 保存或更新当前用户指定类型的配置
     *
     * @param configType 配置类型
     * @param configContent 配置内容 JSON 字符串
     */
    void save(String configType, String configContent);
}