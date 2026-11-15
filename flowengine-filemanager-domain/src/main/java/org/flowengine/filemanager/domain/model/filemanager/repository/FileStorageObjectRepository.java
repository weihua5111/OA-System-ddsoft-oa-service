package org.flowengine.filemanager.domain.model.filemanager.repository;

/**
 * 20261115-chenweihua：P1-08 内容寻址存储对象仓储接口（物理去重 + 引用计数）。
 */
public interface FileStorageObjectRepository {

    /** 按内容哈希查物理路径；无则 null */
    String findPathByHash(String contentHash);

    /** 按物理路径查对象ID；无则 null（存量文件无台账行） */
    Long findIdByPath(String physicalPath);

    /** 登记新对象（ref_count=1），返回对象ID */
    long register(String contentHash, String physicalPath, long sizeBytes, String suffix);

    /** 引用计数 +1（原子） */
    void incrementRef(Long id);

    /** 引用计数 -1（原子），返回减后的计数 */
    long decrementRef(Long id);

    /** 删除台账行（物理文件由调用方删） */
    void deleteObject(Long id);
}