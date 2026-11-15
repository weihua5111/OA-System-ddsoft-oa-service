package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerAuthPO;

import java.util.List;

/**
 * 20260328-陈伟华-文件权限 Mapper
 */
@Mapper
public interface FeFileManagerAuthMapper {

    /**
     * 20260328-陈伟华-查询文件权限列表
     */
    List<FeFileManagerAuthPO> selectByFileId(@Param("fileId") Long fileId);

    /**
     * 20260328-陈伟华-查询用户在指定文件上的权限
     */
    FeFileManagerAuthPO selectUserAuth(@Param("fileId") Long fileId,
                                        @Param("authObjId") String authObjId,
                                        @Param("authObjType") String authObjType);

    /**
     * 20261115-chenweihua：P1-09 批量取多文件上同一用户的授权（一次查询）
     */
    java.util.List<FeFileManagerAuthPO> selectUserAuthsByFileIds(@Param("fileIds") java.util.List<Long> fileIds,
                                        @Param("authObjId") String authObjId,
                                        @Param("authObjType") String authObjType);

    /**
     * 20260328-陈伟华-插入权限
     */
    int insert(FeFileManagerAuthPO po);

    /**
     * 20260328-陈伟华-批量插入权限
     */
    int insertBatch(@Param("list") List<FeFileManagerAuthPO> list);

    /**
     * 20260328-陈伟华-删除文件权限
     */
    int deleteByFileId(@Param("fileId") Long fileId);

    /**
     * 20260328-陈伟华-删除无效权限
     */
    int deleteNullAuthType();

    /**
     * 20260401-删除继承权限
     */
    int deleteInheritedByFileId(@Param("fileId") Long fileId);

    /**
     * 20260401-插入或更新权限
     */
    int insertOrUpdate(FeFileManagerAuthPO po);

    /**
     * 20260401-更新权限
     */
    int updateById(FeFileManagerAuthPO po);

    /**
     * 20260907-chenweihua-根据ID删除权限
     */
    int deleteById(@Param("id") Long id);

    /**
     * 20260401-查询指定权限类型的权限列表
     */
    @org.apache.ibatis.annotations.Select("SELECT * FROM fe_file_manager_auth WHERE file_id = #{fileId} AND del_flag = '0'")
    List<FeFileManagerAuthPO> selectAllByFileId(@Param("fileId") Long fileId);
}
