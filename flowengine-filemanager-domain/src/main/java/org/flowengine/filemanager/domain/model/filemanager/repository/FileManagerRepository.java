package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileRecord;

import java.util.List;
import java.util.Optional;

/**
 * 文件管理仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：文件管理的持久化操作，不包含业务逻辑
 */
public interface FileManagerRepository {

    /**
     * 根据ID查询文件
     * @param id 文件ID
     * @return 文件记录，不存在时返回空
     */
    Optional<FileRecord> findById(Long id);

    /**
     * 保存文件
     * @param fileRecord 文件记录
     * @return 保存后的文件记录
     */
    FileRecord save(FileRecord fileRecord);

    /**
     * 更新文件
     * @param fileRecord 文件记录
     * @return 更新后的文件记录
     */
    FileRecord update(FileRecord fileRecord);

    /**
     * 删除文件
     * @param id 文件ID
     */
    void deleteById(Long id);

    /**
     * 根据文件路径查询文件
     * @param filePath 文件路径
     * @return 文件记录，不存在时返回空
     */
    Optional<FileRecord> findByPath(String filePath);

    /**
     * 根据父目录ID查询文件列表
     * @param parentId 父目录ID
     * @return 文件列表
     */
    List<FileRecord> findByParentId(Long parentId);

    /**
     * 根据文件名查询文件
     * @param fileName 文件名
     * @return 文件列表
     */
    List<FileRecord> findByName(String fileName);

    /**
     * 检查文件是否存在
     * @param filePath 文件路径
     * @return 是否存在
     */
    boolean existsByPath(String filePath);
}