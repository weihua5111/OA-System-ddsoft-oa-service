package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileStorageObjectRepository;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * 20261115-chenweihua：P1-08 物理去重服务（内容寻址 + 引用计数）。
 *
 * <p>上传合并后对全文算 SHA-256：命中已有对象则复用其物理路径（引用+1，删本次合并的临时文件），
 * 否则把本次落盘文件登记为新对象。删除文件时引用-1，归零才真正删物理文件。</p>
 *
 * <p>向后兼容：去重上线前的存量文件无台账行，release 返回 true 交由调用方按旧逻辑直接删物理文件。
 * 哈希计算/复用判定在事务外执行（规范 §3.1 事务内禁文件 IO）；台账写入为单条 SQL。</p>
 */
@Slf4j
@Service
public class StorageDedupService {

    private final FileStorageObjectRepository objectRepository;
    private final FileStorage fileStorage;

    public StorageDedupService(FileStorageObjectRepository objectRepository, FileStorage fileStorage) {
        this.objectRepository = objectRepository;
        this.fileStorage = fileStorage;
    }

    /**
     * 登记或复用内容对象，返回最终应写入文件记录的物理路径。
     * 命中已有对象时删除本次新落盘的 newPath（若不同），复用共享路径。
     *
     * @param newPath 本次合并落盘的物理路径
     * @param sizeBytes 文件大小
     * @param suffix 扩展名
     * @return  canonical 物理路径（可能等于 newPath，也可能是已有对象路径）
     */
    public String registerOrReuse(String newPath, long sizeBytes, String suffix) {
        String hash = sha256(newPath);
        if (hash == null) {
            // 哈希失败不阻断上传：按无去重处理
            return newPath;
        }
        String existingPath = objectRepository.findPathByHash(hash);
        if (existingPath != null) {
            Long id = objectRepository.findIdByPath(existingPath);
            if (id != null) {
                objectRepository.incrementRef(id);
            }
            if (!existingPath.equals(newPath)) {
                fileStorage.delete(newPath);
            }
            log.info("[去重] 命中已有对象，复用物理文件: hash={}, path={}", hash, existingPath);
            return existingPath;
        }
        objectRepository.register(hash, newPath, sizeBytes, suffix);
        return newPath;
    }

    /**
     * 释放一次引用。返回 true 表示调用方应删除物理文件（引用归零或存量无台账）；
     * 返回 false 表示仍有其它文件引用，不能删物理文件。
     */
    public boolean release(String physicalPath) {
        if (physicalPath == null || physicalPath.isEmpty()) {
            return false;
        }
        Long id = objectRepository.findIdByPath(physicalPath);
        if (id == null) {
            // 存量文件（无台账行）：按旧逻辑直接删
            return true;
        }
        long remaining = objectRepository.decrementRef(id);
        if (remaining <= 0) {
            objectRepository.deleteObject(id);
            return true;
        }
        return false;
    }

    /**
     * 流式全文 SHA-256（8KB 缓冲，内存恒定）。失败返回 null。
     */
    private String sha256(String physicalPath) {
        try (InputStream in = fileStorage.open(physicalPath)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) != -1) {
                digest.update(buffer, 0, n);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (Exception e) {
            log.warn("[去重] 计算内容哈希失败，跳过去重: path={}", physicalPath, e);
            return null;
        }
    }
}