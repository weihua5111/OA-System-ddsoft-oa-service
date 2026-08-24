package org.flowengine.common.oss.core;

/**
 * OSS 客户端接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OssClient {

    /**
     * 上传 byte[] 数据到 OSS
     */
    org.flowengine.common.oss.entity.UploadResult uploadSuffix(byte[] data, String suffix, String contentType);

    /**
     * 上传文件到 OSS
     */
    org.flowengine.common.oss.entity.UploadResult uploadSuffix(java.io.File file, String suffix);

    /**
     * 删除云存储服务中指定路径下文件
     */
    void delete(String path);

    /**
     * 获取云存储服务的URL
     */
    String getUrl();

    /**
     * 获取服务商
     */
    String getConfigKey();

    /**
     * 创建下载请求的预签名URL
     */
    String createPresignedGetUrl(String objectKey, java.time.Duration expiredTime);

    /**
     * 创建上传请求的预签名URL
     */
    String createPresignedPutUrl(String objectKey, java.time.Duration expiredTime, java.util.Map<String, String> metadata);

}
