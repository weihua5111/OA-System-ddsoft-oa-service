package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerAuthPO;

import java.util.List;

/**
 * 文件权限 Mapper
 */
@Mapper
public interface FeFileManagerAuthMapper {

    /**
     * 查询文件权限列表
     */
    List<FeFileManagerAuthPO> selectByFileId(@Param("fileId") Long fileId);

    /**
     * 查询用户在指定文件上的权限
     */
    FeFileManagerAuthPO selectUserAuth(@Param("fileId") Long fileId,
                                        @Param("authObjId") String authObjId,
                                        @Param("authObjType") String authObjType);

    /**
     * 09 批量取多文件上同一用户的授权（一次查询）
     */
    java.util.List<FeFileManagerAuthPO> selectUserAuthsByFileIds(@Param("fileIds") java.util.List<Long> fileIds,
                                        @Param("authObjId") String authObjId,
                                        @Param("authObjType") String authObjType);

    /**
     * 插入权限
     */
    int insert(FeFileManagerAuthPO po);

    /**
     * 批量插入权限
     */
    int insertBatch(@Param("list") List<FeFileManagerAuthPO> list);

    /**
     * 删除文件权限
     */
    int deleteByFileId(@Param("fileId") Long fileId);

    /**
     * 删除无效权限
     */
    int deleteNullAuthType();

    /**
     */
    int deleteInheritedByFileId(@Param("fileId") Long fileId);

    /**
     */
    int insertOrUpdate(FeFileManagerAuthPO po);

    /**
     */
    int updateById(FeFileManagerAuthPO po);

    /**
     * 根据ID删除权限
     */
    int deleteById(@Param("id") Long id);

    /**
     */
    @org.apache.ibatis.annotations.Select("SELECT * FROM fe_file_manager_auth WHERE file_id = #{fileId} AND del_flag = '0'")
    List<FeFileManagerAuthPO> selectAllByFileId(@Param("fileId") Long fileId);
}
