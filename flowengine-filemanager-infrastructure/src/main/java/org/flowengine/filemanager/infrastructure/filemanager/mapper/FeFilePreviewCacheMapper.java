package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFilePreviewCachePO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 预览缓存 Mapper
 */
@Mapper
public interface FeFilePreviewCacheMapper {

    /**
     */
    @Select("SELECT * FROM fe_file_preview_cache WHERE file_id = #{fileId} AND page_range = #{pageRange} LIMIT 1")
    FeFilePreviewCachePO selectByFileIdAndRange(@Param("fileId") Long fileId, @Param("pageRange") String pageRange);

    /**
     */
    @Select("SELECT COUNT(*) FROM fe_file_preview_cache WHERE file_id = #{fileId} AND page_range = #{pageRange} AND cache_path IS NOT NULL")
    int existsValidCache(@Param("fileId") Long fileId, @Param("pageRange") String pageRange);

    /**
     */
    int insert(FeFilePreviewCachePO po);

    /**
     */
    int updateById(FeFilePreviewCachePO po);

    /**
     */
    @Update("UPDATE fe_file_preview_cache SET hit_count = hit_count + 1, last_hit_time = #{now} WHERE id = #{id}")
    int incrementHitCount(@Param("id") Long id, @Param("now") LocalDateTime now);

    /**
     */
    @Select("SELECT * FROM fe_file_preview_cache WHERE expire_time < #{now}")
    List<FeFilePreviewCachePO> selectExpiredCaches(@Param("now") LocalDateTime now);

    /**
     */
    int deleteById(@Param("id") Long id);

    /**
     */
    int deleteByFileId(@Param("fileId") Long fileId);

    /**
     */
    @Select("SELECT * FROM fe_file_preview_cache WHERE expire_time > #{now} ORDER BY hit_count DESC LIMIT #{limit}")
    List<FeFilePreviewCachePO> selectHotCaches(@Param("now") LocalDateTime now, @Param("limit") int limit);

    /**
     */
    @Select("SELECT * FROM fe_file_preview_cache WHERE file_path = #{filePath} AND file_hash = #{fileHash} LIMIT 1")
    FeFilePreviewCachePO selectByFileAndHash(@Param("filePath") String filePath, @Param("fileHash") String fileHash);

    /**
     */
    @Delete("DELETE FROM fe_file_preview_cache WHERE expire_time < CURRENT_TIMESTAMP")
    int deleteExpired();
}
