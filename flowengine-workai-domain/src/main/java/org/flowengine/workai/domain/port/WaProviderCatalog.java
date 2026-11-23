package org.flowengine.workai.domain.port;

import org.flowengine.workai.domain.model.WaProviderConfig;

import java.util.List;
import java.util.Optional;

/**
 * 可用模型目录端口。
 *
 * <p>当前实现来自配置文件（环境变量），后续换成「admin 在后台维护的库表」时，
 * 只要换一个实现类，应用层与接口层都不用改 —— 这正是把它做成端口而不是直接读配置的原因。
 */
public interface WaProviderCatalog {

    /** 已配置且可用的模型（未配置齐全的不会出现在这里） */
    List<WaProviderConfig> listEnabled();

    /** 按供应商键取默认连接；找不到返回 empty */
    Optional<WaProviderConfig> findByProviderKey(String providerKey);
}
