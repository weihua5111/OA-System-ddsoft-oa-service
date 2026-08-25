package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerShareUserPO;

import java.util.List;
import java.util.Map;

/**
 * 20260328-陈伟华-分享用户关联 Mapper
 */
@Mapper
public interface FeFileManagerShareUserMapper {

    /**
     * 20260328-陈伟华-查询分享用户列表
     */
    List<FeFileManagerShareUserPO> selectByShareId(@Param("shareId") Long shareId);

    /**
     * 20260328-陈伟华-查询用户在分享中的记录
     */
    FeFileManagerShareUserPO selectByUserAndShare(@Param("shareId") Long shareId,
                                                  @Param("userId") String userId);

    /**
     * 20260328-陈伟华-批量插入分享用户
     */
    int insertBatch(@Param("list") List<FeFileManagerShareUserPO> list);

    /**
     * 20260428-插入分享用户
     */
    int insert(FeFileManagerShareUserPO po);

    /**
     * 20260328-陈伟华-标记为已读
     */
    int markRead(@Param("shareId") Long shareId, @Param("userId") String userId);

    /**
     * 20260328-陈伟华-删除分享用户关联
     */
    int deleteByShareId(@Param("shareId") Long shareId);

    /**
     * 20260428-根据分享ID查询分享用户列表（带文件信息）
     */
    @Select("SELECT su.*, s.file_id, s.share_type, s.create_time as share_time " +
            "FROM fe_file_manager_share_user su " +
            "LEFT JOIN fe_file_manager_share s ON su.share_id = s.id " +
            "WHERE su.share_id = #{shareId} AND s.del_flag = '0' " +
            "ORDER BY su.id DESC")
    List<Map<String, Object>> selectUserListByShareId(@Param("shareId") Long shareId);

    /**
     * 20260603-删除过期分享的用户关联记录
     */
    int deleteByExpiredShares();

    /**
     * 20260603-删除文件已删除分享的用户关联记录
     */
    int deleteByFileNotExistsShares();

    /**
     * 20260603-统计删除的过期分享用户记录数
     */
    int countDeletedByExpiredShares();

    /**
     * 20260603-统计删除的文件已删除分享用户记录数
     */
    int countDeletedByFileNotExistsShares();
}
