package org.flowengine.system.service;

import org.flowengine.system.domain.bo.SysWebsocketConfigBo;
import org.flowengine.system.domain.vo.SysWebsocketConfigVo;

import java.util.List;

/**
 * WebSocket限流配置 服务层
 *
 * @author 陈伟华
 */
public interface ISysWebsocketConfigService {

    /**
     * 查询所有WebSocket限流配置
     *
     * @return 配置列表
     */
    List<SysWebsocketConfigVo> selectWebsocketConfigList();

    /**
     * 新增WebSocket限流配置
     *
     * @param bo 配置信息
     * @return 结果
     */
    int insertWebsocketConfig(SysWebsocketConfigBo bo);

    /**
     * 根据ID查询配置
     *
     * @param id 配置ID
     * @return 配置信息
     */
    SysWebsocketConfigVo selectWebsocketConfigById(Long id);

    /**
     * 根据配置键查询配置
     *
     * @param configKey 配置键
     * @return 配置信息
     */
    SysWebsocketConfigVo selectWebsocketConfigByKey(String configKey);

    /**
     * 修改配置
     *
     * @param bo 配置信息
     * @return 结果
     */
    int updateWebsocketConfig(SysWebsocketConfigBo bo);

    /**
     * 重置配置为默认值
     *
     * @param id 配置ID
     * @return 结果
     */
    int resetWebsocketConfig(Long id);

    /**
     * 重置所有配置为默认值
     *
     * @return 结果
     */
    int resetAllWebsocketConfig();

    /**
     * 刷新配置缓存
     */
    void refreshConfigCache();

    /**
     * 获取配置值（供限流器使用）
     *
     * @param configKey 配置键
     * @param defaultValue 默认值
     * @return 配置值
     */
    int getConfigValue(String configKey, int defaultValue);

}
