package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerSharePO;

import java.util.List;
import java.util.Map;

/**
 * 20260328-陈伟华-文件分享 Mapper
 */
@Mapper
public interface FeFileManagerShareMapper {

    /**
     * 20260328-陈伟华-根据分享码查询
     */
    FeFileManagerSharePO selectByShareCode(@Param("shareCode") String shareCode);

    /**
     * 根据ID查询分享
     */
    FeFileManagerSharePO selectById(@Param("id") Long id);

    /**
     * 20260328-陈伟华-查询用户的分享列表
     */
    List<FeFileManagerSharePO> selectByUserId(@Param("createBy") String createBy);

    /**
     * 查询文件的分享列表
     */
    List<FeFileManagerSharePO> selectByFileId(@Param("fileId") Long fileId);

    /**
     * 20260328-陈伟华-查询用户的分享列表
     */
    List<Map<String, Object>> selectMyShareList(@Param("createBy") String createBy,
                                                   @Param("offset") int offset,
                                                   @Param("limit") int limit);

    /**
     * 20260328-陈伟华-查询发给我的分享列表
     */
    List<Map<String, Object>> selectToMeShareList(@Param("userId") String userId,
                                                    @Param("offset") int offset,
                                                    @Param("limit") int limit);

    /**
     * 20260328-陈伟华-查询分享的文件
     */
    List<Map<String, Object>> selectShareFiles(@Param("shareCode") String shareCode);

    /**
     * 20260328-陈伟华-插入分享
     */
    int insert(FeFileManagerSharePO po);

    /**
     * 20260328-陈伟华-更新分享
     */
    int updateById(FeFileManagerSharePO po);

    /**
     * 20260328-陈伟华-删除分享
     */
    int deleteByShareCode(@Param("shareCode") String shareCode);

    /**
     * 根据ID删除分享
     */
    int deleteById(@Param("id") Long id);

    /**
     * 根据文件ID删除分享
     */
    int deleteByFileId(@Param("fileId") Long fileId);

    /**
     * 20260328-陈伟华-删除过期分享
     */
    int deleteExpired();

    /**
     * 20260328-陈伟华-更新分享浏览次数
     */
    int incrementViewCount(@Param("shareCode") String shareCode);

    /**
     * 20260603-删除文件已删除的分享关联
     */
    int deleteByFileNotExists();

    /**
     * 20260603-统计过期分享数量
     */
    int countExpired();

    /**
     * 20260603-统计文件已删除的分享数量
     */
    int countByFileNotExists();
}
