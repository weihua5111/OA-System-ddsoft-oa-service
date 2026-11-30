package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerShareUserPO;

import java.util.List;
import java.util.Map;

/**
 * 分享用户关联 Mapper
 */
@Mapper
public interface FeFileManagerShareUserMapper {

    /**
     * 查询分享用户列表
     */
    List<FeFileManagerShareUserPO> selectByShareId(@Param("shareId") Long shareId);

    /**
     * 查询用户在分享中的记录
     */
    FeFileManagerShareUserPO selectByUserAndShare(@Param("shareId") Long shareId,
                                                  @Param("userId") String userId);

    /**
     * 批量插入分享用户
     */
    int insertBatch(@Param("list") List<FeFileManagerShareUserPO> list);

    /**
     */
    int insert(FeFileManagerShareUserPO po);

    /**
     * 标记为已读
     */
    int markRead(@Param("shareId") Long shareId, @Param("userId") String userId);

    /**
     * 删除分享用户关联
     */
    int deleteByShareId(@Param("shareId") Long shareId);

    /**
     */
    @Select("SELECT su.*, s.file_id, s.share_type, s.create_time as share_time " +
            "FROM fe_file_manager_share_user su " +
            "LEFT JOIN fe_file_manager_share s ON su.share_id = s.id " +
            "WHERE su.share_id = #{shareId} AND s.del_flag = '0' " +
            "ORDER BY su.id DESC")
    List<Map<String, Object>> selectUserListByShareId(@Param("shareId") Long shareId);

    /**
     */
    int deleteByExpiredShares();

    /**
     */
    int deleteByFileNotExistsShares();

    /**
     */
    int countDeletedByExpiredShares();

    /**
     */
    int countDeletedByFileNotExistsShares();
}
