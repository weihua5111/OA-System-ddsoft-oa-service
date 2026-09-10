package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileUploadSlice;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 文件分片上传记录仓储接口
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：文件分片上传记录的持久化操作
 */
public interface FileUploadSliceRepository {
    
    /**
     * 保存分片记录
     * @param slice 分片记录
     * @return 保存后的分片记录
     */
    FileUploadSlice save(FileUploadSlice slice);
    
    /**
     * 根据ID查询分片记录
     * @param id 分片记录ID
     * @return 分片记录
     */
    Optional<FileUploadSlice> findById(Long id);
    
    /**
     * 根据上传ID查询第一个分片
     * @param uploadId 上传ID
     * @return 第一个分片记录
     */
    Optional<FileUploadSlice> findFirstByUploadId(String uploadId);
    
    /**
     * 根据上传ID查询所有分片
     * @param uploadId 上传ID
     * @return 分片记录列表
     */
    List<FileUploadSlice> findByUploadId(String uploadId);
    
    /**
     * 删除分片记录
     * @param id 分片记录ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);
    
    /**
     * 根据上传ID删除所有分片
     * @param uploadId 上传ID
     * @return 删除的记录数
     */
    int deleteByUploadId(String uploadId);
    
    /**
     * 更新分片状态
     * @param id 分片记录ID
     * @param status 状态
     * @return 是否更新成功
     */
    boolean updateStatus(Long id, String status);
    
    /**
     * 更新分片上传进度
     * @param id 分片记录ID
     * @param chunkUploaded 已上传分片数
     * @return 是否更新成功
     */
    boolean updateChunkUploaded(Long id, Integer chunkUploaded);
    
    /**
     * 根据上传ID更新所有分片状态
     * @param uploadId 上传ID
     * @param status 状态
     * @return 更新的记录数
     */
    int updateStatusByUploadId(String uploadId, String status);
    
    /**
     * 更新分片记录
     * @param slice 分片记录
     * @return 是否更新成功
     */
    boolean update(FileUploadSlice slice);
    
    /**
     * 删除过期的分片记录
     * @param expireTime 过期时间
     * @return 删除的记录数
     */
    int deleteExpiredByExpireTime(java.time.LocalDateTime expireTime);
}