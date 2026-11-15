package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerRecyclePO;

import java.util.List;
import java.util.Map;

/**
 * 20260328-陈伟华-文件回收站 Mapper
 */
@Mapper
public interface FeFileManagerRecycleMapper {

    /**
     * 20260328-陈伟华-查询回收站列表
     */
    List<Map<String, Object>> selectRecycleList(@Param("deleteBy") String deleteBy,
                                                  @Param("offset") int offset,
                                                  @Param("limit") int limit);

    /**
     * 20260328-陈伟华-查询回收站总数
     */
    Integer selectRecycleCount(@Param("deleteBy") String deleteBy);

    /**
     * 20260328-陈伟华-插入回收站记录
     */
    int insert(FeFileManagerRecyclePO po);

    /**
     * 20260328-陈伟华-批量插入回收站记录
     */
    int insertBatch(@Param("list") List<FeFileManagerRecyclePO> list);

    /**
     * 20260328-陈伟华-根据文件ID删除
     */
    int deleteByFileId(@Param("fileId") Long fileId);

    /**
     * 20260328-陈伟华-删除过期记录
     */
    int deleteExpired();

    /**
     * 20261115-chenweihua：P0-01 查询已到期的回收站记录（分批，供联动清理主表与物理文件）
     */
    List<FeFileManagerRecyclePO> selectExpired(@Param("limit") int limit);

    /**
     * 20260328-陈伟华-根据ID删除
     */
    int deleteById(@Param("id") Long id);

    /**
     * 20260603-清空回收站-查询指定用户的所有回收站记录（分页，MAX_VALUE时返回全部）
     */
    List<FeFileManagerRecyclePO> selectRecycleListByUser(@Param("deleteBy") String deleteBy,
                                                          @Param("offset") int offset,
                                                          @Param("limit") int limit);

    /**
     * 20260603-清空回收站-查询所有用户的回收站记录（管理员用）
     */
    List<FeFileManagerRecyclePO> selectAllRecycleRecords();

    /**
     * 20260603-清空回收站-删除指定用户的所有回收站记录
     */
    int deleteAllByUserId(@Param("deleteBy") String deleteBy);

    /**
     * 20260603-清空回收站-删除所有用户的回收站记录（管理员用）
     */
    int deleteAllRecycleRecords();

    /**
     * 20260603-根据文件ID查询回收站记录
     */
    FeFileManagerRecyclePO selectByFileId(@Param("fileId") Long fileId);
}
