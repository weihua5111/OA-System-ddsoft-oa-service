package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileUploadSlicePO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 分片上传 Mapper
 */
@Mapper
public interface FeFileUploadSliceMapper extends BaseMapper<FeFileUploadSlicePO> {

    /**
     */
    @Select("SELECT * FROM fe_file_upload_slice WHERE upload_id = #{uploadId} ORDER BY slice_index")
    List<FeFileUploadSlicePO> selectByUploadId(@Param("uploadId") String uploadId);

    /**
     */
    @Select("SELECT COUNT(*) FROM fe_file_upload_slice WHERE upload_id = #{uploadId}")
    int countByUploadId(@Param("uploadId") String uploadId);

    /**
     */
    @Select("SELECT COUNT(*) FROM fe_file_upload_slice WHERE upload_id = #{uploadId} AND slice_index = #{sliceIndex}")
    int existsByUploadIdAndSliceIndex(@Param("uploadId") String uploadId, @Param("sliceIndex") int sliceIndex);

    /**
     */
    @Select("SELECT * FROM fe_file_upload_slice WHERE upload_id = #{uploadId} LIMIT 1")
    FeFileUploadSlicePO selectFirstByUploadId(@Param("uploadId") String uploadId);

    /**
     */
    @Update("UPDATE fe_file_upload_slice SET status = #{status} WHERE upload_id = #{uploadId}")
    int updateStatusByUploadId(@Param("uploadId") String uploadId, @Param("status") String status);

    /**
     */
    @Update("UPDATE fe_file_upload_slice SET status = #{status}, chunk_uploaded = #{chunkUploaded} WHERE upload_id = #{uploadId}")
    int updateStatusAndChunkByUploadId(@Param("uploadId") String uploadId, @Param("status") String status, @Param("chunkUploaded") int chunkUploaded);

    /**
     */
    @Select("SELECT * FROM fe_file_upload_slice WHERE expire_time < #{now} AND status = 'uploading'")
    List<FeFileUploadSlicePO> selectExpiredRecords(@Param("now") LocalDateTime now);

    /**
     */
    int deleteByUploadId(@Param("uploadId") String uploadId);

    /**
     */
    @Select("SELECT DISTINCT upload_id FROM fe_file_upload_slice WHERE status = 'uploading'")
    List<String> selectUploadingUploadIds();
}
