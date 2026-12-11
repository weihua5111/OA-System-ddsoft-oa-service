package org.flowengine.community.domain.service;

/**
 * 社区幂等 Token 端口。
 *
 * 接口在领域层定义，Redis 实现留在基础设施层（CommunityIdempotentService），
 * 接口层只依赖本接口，避免反向依赖基础设施模块（M3 同域门禁）。
 * 方法集取调用方实际用到的最小子集：仅「验证并消费 Token」。
 */
public interface CommunityIdempotentPort {

    /**
     * 验证并消费幂等Token
     *
     * @param token 幂等Token
     * @return true-验证通过（首次请求），false-重复请求
     */
    boolean validateAndConsumeToken(String token);
}