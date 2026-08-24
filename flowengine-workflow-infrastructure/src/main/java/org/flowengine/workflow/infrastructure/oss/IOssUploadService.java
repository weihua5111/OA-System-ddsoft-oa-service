package org.flowengine.workflow.infrastructure.oss;

/**
 * OSS文件上传服务接口
 * 
 * 封装文件上传操作，底层存储可异
 * 实现类可以对：
 * - 本地存储
 * - MinIO
 * - 阿里云OSS
 * - 华为OBS
 * - 七牛云等
 * 
 * @author ChenWeihua
 */
public interface IOssUploadService {

    /**
     * 上传文件
     *
     * @param data 文件数据
     * @param path 存储路径
     * @return 访问URL
     */
    String upload(byte[] data, String path);

    /**
     * 上传文件
     *
     * @param data     文件数据
     * @param path     存储路径
     * @param fileName 原始文件名
     * @return 访问URL
     */
    String upload(byte[] data, String path, String fileName);

    /**
     * 获取上传路径
     *
     * @param path 存储路径
     * @return 访问URL
     */
    String getUploadPath(String path);

    /**
     * 删除文件
     *
     * @param path 存储路径
     * @return 是否删除成功
     */
    boolean delete(String path);

    /**
     * 文件是否存在
     *
     * @param path 存储路径
     * @return 是否存在
     */
    boolean exists(String path);
}
