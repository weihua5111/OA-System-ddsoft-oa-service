package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileUploadSlicePO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260330-文件管理-分片上传 Mapper
 */
@Mapper
public interface FeFileUploadSliceMapper {

    /**
     * 20260330-根据上传批次ID查询
     */
    @Select("SELECT * FROM fe_file_upload_slice WHERE upload_id = #{uploadId} ORDER BY slice_index")
    List<FeFileUploadSlicePO> selectByUploadId(@Param("uploadId") String uploadId);

    /**
     * 20260330-根据上传批次ID查询已完成分片的数量
     */
    @Select("SELECT COUNT(*) FROM fe_file_upload_slice WHERE upload_id = #{uploadId}")
    int countByUploadId(@Param("uploadId") String uploadId);

    /**
     * 20260330-检查分片是否已存在
     */
    @Select("SELECT COUNT(*) FROM fe_file_upload_slice WHERE upload_id = #{uploadId} AND slice_index = #{sliceIndex}")
    int existsByUploadIdAndSliceIndex(@Param("uploadId") String uploadId, @Param("sliceIndex") int sliceIndex);

    /**
     * 20260330-查询上传记录（去重）
     */
    @Select("SELECT * FROM fe_file_upload_slice WHERE upload_id = #{uploadId} LIMIT 1")
    FeFileUploadSlicePO selectFirstByUploadId(@Param("uploadId") String uploadId);

    /**
     * 20260330-插入分片记录
     */
    int insert(FeFileUploadSlicePO po);

    /**
     * 20260330-更新分片记录
     */
    int updateById(FeFileUploadSlicePO po);

    /**
     * 20260330-更新上传状态
     */
    @Update("UPDATE fe_file_upload_slice SET status = #{status} WHERE upload_id = #{uploadId}")
    int updateStatusByUploadId(@Param("uploadId") String uploadId, @Param("status") String status);

    /**
     * 20260407-更新上传状态和已上传分片数（批量）
     */
    @Update("UPDATE fe_file_upload_slice SET status = #{status}, chunk_uploaded = #{chunkUploaded} WHERE upload_id = #{uploadId}")
    int updateStatusAndChunkByUploadId(@Param("uploadId") String uploadId, @Param("status") String status, @Param("chunkUploaded") int chunkUploaded);

    /**
     * 20260330-查询过期的上传记录
     */
    @Select("SELECT * FROM fe_file_upload_slice WHERE expire_time < #{now} AND status = 'uploading'")
    List<FeFileUploadSlicePO> selectExpiredRecords(@Param("now") LocalDateTime now);

    /**
     * 20260330-删除上传批次的所有分片
     */
    int deleteByUploadId(@Param("uploadId") String uploadId);

    /**
     * 20260330-查询正在上传的记录
     */
    @Select("SELECT DISTINCT upload_id FROM fe_file_upload_slice WHERE status = 'uploading'")
    List<String> selectUploadingUploadIds();
}
