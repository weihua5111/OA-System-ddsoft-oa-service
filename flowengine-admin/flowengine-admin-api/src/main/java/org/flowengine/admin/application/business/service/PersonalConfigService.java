package org.flowengine.admin.application.business.service;

/**
 * 个人设置-系统配置 KV 服务
 * 以 config_key 唯一键存取 JSON 值，保存返回真实写库结果，杜绝"假成功"
 *
 * @author ChenWeihua
 */
public interface PersonalConfigService {

    /**
     * 按配置键读取配置值（JSON 文本），不存在返回 null
     */
    String getValue(String configKey);

    /**
     * 保存配置值（存在则更新、不存在则插入），返回真实写库结果
     *
     * @param configKey   配置键
     * @param configValue 配置值 JSON 文本
     * @param description 配置说明（可空）
     * @return true=落库成功；false=落库失败（调用方必须据此返回失败，禁止假成功）
     */
    boolean saveValue(String configKey, String configValue, String description);
}