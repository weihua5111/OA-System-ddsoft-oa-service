package org.flowengine.dataquery.domain.ports;

/**
 * 公开端限流端口（匿名链接可能被爬，防刷放在应用层编排、实现在 infrastructure）。
 */
public interface QueryRateLimiter {

    /**
     * @param bucket 限流维度（本模块用 IP）
     * @return true=放行；false=超出频率
     */
    boolean allow(String bucket);
}
