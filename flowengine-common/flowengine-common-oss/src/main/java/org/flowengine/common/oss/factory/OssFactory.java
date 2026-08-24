package org.flowengine.common.oss.factory;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.constant.CacheNames;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.core.utils.JsonUtils;
import org.flowengine.common.oss.core.OssClient;
import org.flowengine.common.oss.enums.AccessPolicyType;
import org.flowengine.common.redis.utils.CacheUtils;
import org.flowengine.common.redis.utils.RedisUtils;

/**
 * 文件上传Factory
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
public class OssFactory {

    /**
     * 获取默认实例
     */
    public static OssClient instance() {
        String configKey = RedisUtils.getCacheObject("oss:default:configKey");
        if (StringUtils.isEmpty(configKey)) {
            throw new RuntimeException("文件存储服务类型无法找到!");
        }
        return instance(configKey);
    }

    /**
     * 根据类型获取实例
     */
    public static OssClient instance(String configKey) {
        throw new UnsupportedOperationException("请在 flowengine-oss 模块中实现 OssFactory");
    }

}
