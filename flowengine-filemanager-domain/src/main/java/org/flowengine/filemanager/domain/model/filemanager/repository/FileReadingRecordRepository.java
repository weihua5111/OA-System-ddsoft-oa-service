package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileReadingRecord;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 文件阅读记录仓储接口
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：文件阅读记录的持久化操作
 */
public interface FileReadingRecordRepository {
    
    /**
     * 保存阅读记录
     * @param record 阅读记录
     * @return 保存后的阅读记录
     */
    FileReadingRecord save(FileReadingRecord record);
    
    /**
     * 根据ID查询阅读记录
     * @param id 阅读记录ID
     * @return 阅读记录
     */
    Optional<FileReadingRecord> findById(Long id);
    
    /**
     * 查询用户对指定文件的未完成阅读记录
     * @param userId 用户ID
     * @param fileId 文件ID
     * @return 未完成的阅读记录
     */
    Optional<FileReadingRecord> findUnfinishedByUserAndFile(String userId, Long fileId);
    
    /**
     * 查询用户的所有阅读记录
     * @param userId 用户ID
     * @return 阅读记录列表
     */
    List<FileReadingRecord> findByUserId(String userId);
    
    /**
     * 查询文件的所有阅读记录
     * @param fileId 文件ID
     * @return 阅读记录列表
     */
    List<FileReadingRecord> findByFileId(Long fileId);
    
    /**
     * 更新阅读记录
     * @param record 阅读记录
     * @return 更新后的阅读记录
     */
    FileReadingRecord update(FileReadingRecord record);
    
    /**
     * 删除阅读记录
     * @param id 阅读记录ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);
    
    /**
     * 结束阅读
     * @param id 阅读记录ID
     * @param endTime 结束时间
     * @return 是否更新成功
     */
    boolean finishReading(Long id, LocalDateTime endTime);
    
    /**
     * 更新阅读状态
     * @param id 阅读记录ID
     * @param status 状态
     * @return 是否更新成功
     */
    boolean updateReadStatus(Long id, String status);
}