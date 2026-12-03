package org.flowengine.community.domain.repository.info;

import java.util.Map;

/**
 * 信息系统配置仓储接口（domain 端口）。
 *
 * <p>application 层通过该端口读写配置，不直接依赖 infrastructure 的 Mapper / PO。</p>
 */
public interface InfoSystemConfigRepository {

    /**
     * 读取所有未删除配置。
     *
     * @return Map&lt;configKey, configValue&gt;
     */
    Map<String, String> findAllConfig();

    /**
     * 保存单个配置（存在则更新，否则新增）。
     *
     * @param configKey   配置键
     * @param configValue 配置值（JSON 字符串）
     * @param remark      配置说明，可为空
     */
    void save(String configKey, String configValue, String remark);
}
