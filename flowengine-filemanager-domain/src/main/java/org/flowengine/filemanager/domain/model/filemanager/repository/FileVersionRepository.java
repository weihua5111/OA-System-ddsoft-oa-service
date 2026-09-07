package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileVersion;

import java.util.List;
import java.util.Optional;

/**
 * 文件版本仓储接口
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：文件版本的持久化操作，不包含业务逻辑
 */
public interface FileVersionRepository {

    /**
     * 根据ID查询文件版本
     * @param id 版本ID
     * @return 文件版本，不存在时返回空
     */
    Optional<FileVersion> findById(Long id);

    /**
     * 根据文件ID查询所有版本
     * @param fileId 文件ID
     * @return 版本列表
     */
    List<FileVersion> findByFileId(Long fileId);

    /**
     * 查询文件的当前版本
     * @param fileId 文件ID
     * @return 当前版本，不存在时返回空
     */
    Optional<FileVersion> findCurrentVersion(Long fileId);

    /**
     * 查询文件的历史版本列表（分页）
     * @param fileId 文件ID
     * @param offset 偏移量
     * @param limit 限制数量
     * @return 历史版本列表
     */
    List<FileVersion> findHistoryVersions(Long fileId, int offset, int limit);

    /**
     * 统计历史版本数量
     * @param fileId 文件ID
     * @return 历史版本数量
     */
    int countHistoryVersions(Long fileId);

    /**
     * 查询文件的最大版本号
     * @param fileId 文件ID
     * @return 最大版本号
     */
    int findMaxVersionNum(Long fileId);

    /**
     * 保存文件版本
     * @param fileVersion 文件版本
     * @return 保存后的文件版本
     */
    FileVersion save(FileVersion fileVersion);

    /**
     * 将文件所有版本设为非当前
     * @param fileId 文件ID
     * @return 影响行数
     */
    int clearCurrentVersion(Long fileId);

    /**
     * 设置版本为当前版本
     * @param id 版本ID
     * @return 影响行数
     */
    int setCurrentVersion(Long id);

    /**
     * 删除文件的所有版本
     * @param fileId 文件ID
     * @return 删除数量
     */
    int deleteByFileId(Long fileId);
}
