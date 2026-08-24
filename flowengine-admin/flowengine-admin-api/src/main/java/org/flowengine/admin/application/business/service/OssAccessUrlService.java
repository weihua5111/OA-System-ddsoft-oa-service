package org.flowengine.admin.application.business.service;

import org.flowengine.admin.application.vo.OssAccessUrlVO;

/**
 * 文件访问 URL 服务
 *
 * @author 陈伟华
 */
public interface OssAccessUrlService {

    /**
     * 根据 fileId + accessType 获取最新可用 URL。
     * 永久 URL：直接拼接 /resource/{fileId}
     * 临时 URL：颁发签名 token（默认 TTL 600 秒）
     */
    OssAccessUrlVO get(Long fileId, String accessType, Integer ttlSeconds);
}