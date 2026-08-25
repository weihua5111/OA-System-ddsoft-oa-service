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
 * 20260330-文件管理-预览缓存 Mapper
 */
@Mapper
public interface FeFilePreviewCacheMapper {

    /**
     * 20260330-根据文件ID查询缓存
     */
    @Select("SELECT * FROM fe_file_preview_cache WHERE file_id = #{fileId} AND page_range = #{pageRange} LIMIT 1")
    FeFilePreviewCachePO selectByFileIdAndRange(@Param("fileId") Long fileId, @Param("pageRange") String pageRange);

    /**
     * 20260330-查询缓存是否存在（用于判断是否命中）
     */
    @Select("SELECT COUNT(*) FROM fe_file_preview_cache WHERE file_id = #{fileId} AND page_range = #{pageRange} AND cache_path IS NOT NULL")
    int existsValidCache(@Param("fileId") Long fileId, @Param("pageRange") String pageRange);

    /**
     * 20260330-插入缓存记录
     */
    int insert(FeFilePreviewCachePO po);

    /**
     * 20260330-更新缓存记录
     */
    int updateById(FeFilePreviewCachePO po);

    /**
     * 20260330-增加命中次数
     */
    @Update("UPDATE fe_file_preview_cache SET hit_count = hit_count + 1, last_hit_time = #{now} WHERE id = #{id}")
    int incrementHitCount(@Param("id") Long id, @Param("now") LocalDateTime now);

    /**
     * 20260330-查询过期的缓存
     */
    @Select("SELECT * FROM fe_file_preview_cache WHERE expire_time < #{now}")
    List<FeFilePreviewCachePO> selectExpiredCaches(@Param("now") LocalDateTime now);

    /**
     * 20260330-删除缓存记录
     */
    int deleteById(@Param("id") Long id);

    /**
     * 20260330-根据文件ID删除缓存
     */
    int deleteByFileId(@Param("fileId") Long fileId);

    /**
     * 20260330-查询热门缓存（用于预热）
     */
    @Select("SELECT * FROM fe_file_preview_cache WHERE expire_time > #{now} ORDER BY hit_count DESC LIMIT #{limit}")
    List<FeFilePreviewCachePO> selectHotCaches(@Param("now") LocalDateTime now, @Param("limit") int limit);

    /**
     * 20260407-根据文件路径和哈希查询缓存
     */
    @Select("SELECT * FROM fe_file_preview_cache WHERE file_path = #{filePath} AND file_hash = #{fileHash} LIMIT 1")
    FeFilePreviewCachePO selectByFileAndHash(@Param("filePath") String filePath, @Param("fileHash") String fileHash);

    /**
     * 20260407-删除过期缓存
     */
    @Delete("DELETE FROM fe_file_preview_cache WHERE expire_time < CURRENT_TIMESTAMP")
    int deleteExpired();
}
