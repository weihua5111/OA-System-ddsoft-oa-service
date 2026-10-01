package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileUserRecordPO;

import java.util.List;
import java.util.Map;

/**
 * 20260330-文件管理-用户文件记录 Mapper
 */
@Mapper
public interface FeFileUserRecordMapper extends BaseMapper<FeFileUserRecordPO> {

    /**
     * 20260330-查询用户的文件记录（最近访问/常用/收藏）
     */
    @Select("SELECT * FROM fe_file_user_record WHERE user_id = #{userId} AND type = #{type} ORDER BY create_time DESC LIMIT #{limit} OFFSET #{offset}")
    List<FeFileUserRecordPO> selectByUserAndType(@Param("userId") String userId, @Param("type") int type, @Param("offset") int offset, @Param("limit") int limit);

    /**
     * 20260330-统计用户的文件记录数量
     */
    @Select("SELECT COUNT(*) FROM fe_file_user_record WHERE user_id = #{userId} AND type = #{type}")
    int countByUserAndType(@Param("userId") String userId, @Param("type") int type);

    /**
     * 20260330-查询用户的收藏列表（带文件详情）
     */
    List<Map<String, Object>> selectFavoriteListWithFile(@Param("userId") String userId, @Param("offset") int offset, @Param("limit") int limit);

    /**
     * 20260330-查询用户的最近访问列表
     */
    List<Map<String, Object>> selectRecentListWithFile(@Param("userId") String userId, @Param("offset") int offset, @Param("limit") int limit);

    /**
     * 20260428-查询用户的常用文件列表（带文件详情）
     */
    List<Map<String, Object>> selectCommonUseListWithFile(@Param("userId") String userId, @Param("offset") int offset, @Param("limit") int limit);

    /**
     * 20260330-检查用户是否已收藏某文件
     */
    @Select("SELECT COUNT(*) FROM fe_file_user_record WHERE user_id = #{userId} AND file_id = #{fileId} AND type = #{type}")
    int countByUserAndFileAndType(@Param("userId") String userId, @Param("fileId") Long fileId, @Param("type") int type);

    /**
     * 20260330-根据用户ID、文件ID、类型删除记录
     */
    int deleteByUserAndFileAndType(@Param("userId") String userId, @Param("fileId") Long fileId, @Param("type") int type);

    /**
     * 20260330-批量查询用户的收藏文件ID
     */
    List<Long> selectFavoriteFileIdsByUserId(@Param("userId") String userId);

    /**
     * 20260330-批量查询用户的最近访问文件ID
     */
    List<Long> selectRecentFileIdsByUserId(@Param("userId") String userId, @Param("limit") int limit);

    // ==================== ✅ 20260604-100%对齐：新增方法 ====================
    // 注意：以下方法的 SQL 实现已在 FeFileUserRecordMapper.xml 中定义
    // Mapper 接口只需要声明方法签名

    /**
     * ✅ 20260604-100%对齐：查询用户所有最近访问记录（无分页，XML中type=1）
     */
    List<Map<String, Object>> selectAllRecentByUserId(@Param("userId") String userId);

    /**
     * ✅ 20260604-100%对齐：查询用户所有常用文件（无分页，XML中type=2）
     */
    List<Map<String, Object>> selectAllCommonUseByUserId(@Param("userId") String userId);

    /**
     * ✅ 20260604-100%对齐：查询用户所有收藏文件（无分页，XML中type=3）
     */
    List<Map<String, Object>> selectAllFavoriteByUserId(@Param("userId") String userId);

    /**
     * ✅ 20260604-100%对齐：查询用户常用文件ID列表（XML中type=2）
     */
    List<Long> selectCommonUseFileIdsByUserId(@Param("userId") String userId);

    /**
     * 20260909-批量插入用户文件记录
     * 
     * 开发时间：2026-09-09
     * 作者：chenweihua
     * 优化：批量操作性能优化
     */
    int insertBatch(@Param("list") List<FeFileUserRecordPO> list);

    /**
     * 20260909-批量删除用户指定类型的记录
     * 
     * 开发时间：2026-09-09
     * 作者：chenweihua
     * 优化：批量操作性能优化
     */
    int deleteByUserAndFileIdsAndType(@Param("userId") String userId, @Param("fileIds") List<Long> fileIds, @Param("type") int type);
}
