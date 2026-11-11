package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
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
     * 20261005-chenweihua-查询包含指定文件的未删除分享（单文件或批量分享）
     * 用于 P0-3 下载越权校验
     */
    List<FeFileManagerSharePO> selectSharesContainingFile(@Param("fileId") Long fileId);

    /**
     * 20261111-chenweihua-免登录分享：分享根节点列表（不含物理路径列）
     */
    List<Map<String, Object>> selectAnonShareFiles(@Param("shareCode") String shareCode);

    /**
     * 20261111-chenweihua-免登录分享：目录下一层子项（不含物理路径列，目录排在文件前）
     */
    List<Map<String, Object>> selectAnonShareChildren(@Param("parentId") Long parentId);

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
     * 20261005-chenweihua-统计发给我的未读分享数
     * <p>
     * 与 {@link #selectToMeShareList} 同口径，但不加分页：角标要的是全量未读条数。
     */
    Long countUnReadToMeShare(@Param("userId") String userId);

    /**
     * 20261026-chenweihua：侧栏计数——我发起的分享数（与 selectMyShareList 同口径）
     */
    Long countMyShare(@Param("createBy") String createBy);

    /**
     * 20261026-chenweihua：侧栏计数——发给我的分享数。
     * COUNT(DISTINCT s.id)：与 selectToMeShareList 的 DISTINCT 对齐，
     * 避免一人多条 share_user 记录把同一分享重复计数。
     */
    Long countToMeShare(@Param("userId") String userId);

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

    // ==================== EmbedPreviewService 需要的扩展方法 ====================

    /**
     * 20260907-chenweihua-更新分享权限
     */
    @Update("UPDATE fe_file_manager_share SET btn_down = #{readAuth}, btn_edit = #{editAuth} WHERE id = #{id}")
    int updatePermissions(@Param("id") Long id, @Param("readAuth") String readAuth, 
                         @Param("downloadAuth") String downloadAuth, @Param("editAuth") String editAuth);

    /**
     * 20260907-chenweihua-根据创建者查询最近的分享
     */
    @Select("SELECT * FROM fe_file_manager_share WHERE create_by = #{createBy} AND del_flag = '0' ORDER BY create_time DESC LIMIT #{limit}")
    List<FeFileManagerSharePO> findRecentByCreateBy(@Param("createBy") String createBy, @Param("limit") int limit);

    /**
     * 20260907-chenweihua-查询文件的有效分享
     */
    @Select("SELECT * FROM fe_file_manager_share WHERE file_id = #{fileId} AND del_flag = '0' AND (expire_time IS NULL OR expire_time > CURRENT_TIMESTAMP)")
    List<FeFileManagerSharePO> findValidByFileId(@Param("fileId") Long fileId);
}
