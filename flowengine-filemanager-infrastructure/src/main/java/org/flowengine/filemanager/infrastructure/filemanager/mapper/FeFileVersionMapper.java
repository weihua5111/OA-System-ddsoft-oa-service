package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileVersionPO;

import java.util.List;

/**
 * 20260330-文件管理-文件版本 Mapper
 * 
 * 注意：XML 中已定义 selectByFileId, selectCurrentVersion, clearCurrentVersion，其他方法使用注解
 */
@Mapper
public interface FeFileVersionMapper {

    /**
     * 20260330-查询文件的所有版本（使用 XML 定义）
     */
    List<FeFileVersionPO> selectByFileId(@Param("fileId") Long fileId);

    /**
     * 20260330-查询文件的当前版本（使用 XML 定义）
     */
    FeFileVersionPO selectCurrentVersion(@Param("fileId") Long fileId);

    /**
     * 20260330-查询文件的最大版本号
     */
    @Select("SELECT COALESCE(MAX(version_num), 0) FROM fe_file_version WHERE file_id = #{fileId}")
    int selectMaxVersionNum(@Param("fileId") Long fileId);

    /**
     * 20260330-插入版本记录（使用 XML 定义）
     */
    int insert(FeFileVersionPO po);

    /**
     * 20260330-将文件所有版本设为非当前（使用 XML 定义）
     */
    int clearCurrentVersion(@Param("fileId") Long fileId);

    /**
     * 20260330-设置版本为当前版本
     */
    @Update("UPDATE fe_file_version SET is_current = 1 WHERE id = #{id}")
    int setCurrentVersion(@Param("id") Long id);

    /**
     * 20260330-根据ID查询
     */
    @Select("SELECT * FROM fe_file_version WHERE id = #{id}")
    FeFileVersionPO selectById(@Param("id") Long id);

    /**
     * 20260330-查询文件的历史版本列表（分页）（使用 XML 定义）
     */
    List<FeFileVersionPO> selectHistoryVersions(@Param("fileId") Long fileId, @Param("offset") int offset, @Param("limit") int limit);

    /**
     * 20260330-统计历史版本数量
     */
    @Select("SELECT COUNT(*) FROM fe_file_version WHERE file_id = #{fileId} AND is_current = 0")
    int countHistoryVersions(@Param("fileId") Long fileId);

    /**
     * 20260330-删除文件的所有版本（使用 XML 定义）
     */
    int deleteByFileId(@Param("fileId") Long fileId);
}
