package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileVersionPO;

import java.util.List;

/**
 * 文件版本 Mapper
 *
 * 注意：XML 中已定义 selectByFileId, selectCurrentVersion, clearCurrentVersion，其他方法使用注解
 */
@Mapper
public interface FeFileVersionMapper {

    /**
     * XML 定义）
     */
    List<FeFileVersionPO> selectByFileId(@Param("fileId") Long fileId);

    /**
     * XML 定义）
     */
    FeFileVersionPO selectCurrentVersion(@Param("fileId") Long fileId);

    /**
     */
    @Select("SELECT COALESCE(MAX(version_num), 0) FROM fe_file_version WHERE file_id = #{fileId}")
    int selectMaxVersionNum(@Param("fileId") Long fileId);

    /**
     * XML 定义）
     */
    int insert(FeFileVersionPO po);

    /**
     * XML 定义）
     */
    int clearCurrentVersion(@Param("fileId") Long fileId);

    /**
     */
    @Update("UPDATE fe_file_version SET is_current = 1 WHERE id = #{id}")
    int setCurrentVersion(@Param("id") Long id);

    /**
     */
    @Select("SELECT * FROM fe_file_version WHERE id = #{id}")
    FeFileVersionPO selectById(@Param("id") Long id);

    /**
     * XML 定义）
     */
    List<FeFileVersionPO> selectHistoryVersions(@Param("fileId") Long fileId, @Param("offset") int offset, @Param("limit") int limit);

    /**
     */
    @Select("SELECT COUNT(*) FROM fe_file_version WHERE file_id = #{fileId} AND is_current = 0")
    int countHistoryVersions(@Param("fileId") Long fileId);

    /**
     * XML 定义）
     */
    int deleteByFileId(@Param("fileId") Long fileId);
}
