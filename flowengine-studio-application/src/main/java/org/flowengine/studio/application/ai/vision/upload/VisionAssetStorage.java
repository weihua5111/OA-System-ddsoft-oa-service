package org.flowengine.studio.application.ai.vision.upload;

/**
 * 20261227-chenweihua STUDIO-AI-21：受管资产二进制存储端口（内容寻址，不把二进制灌入业务库）。
 */
public interface VisionAssetStorage {

    /** 保存元数据剥离后的图片字节，返回存储引用。 */
    String store(String tenantId, String sha256, String extension, byte[] bytes);

    /** 按存储引用读取受管图片字节。 */
    byte[] load(String storageRef);
}
