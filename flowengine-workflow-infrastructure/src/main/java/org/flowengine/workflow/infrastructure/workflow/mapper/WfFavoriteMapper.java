package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.WfFavoritePO;

import java.util.List;

/**
 * 流程收藏Mapper
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface WfFavoriteMapper extends BaseMapper<WfFavoritePO> {

    /**
     * 根据用户ID查询收藏列表
     */
    List<WfFavoritePO> selectByUserId(@Param("userId") String userId);

    /**
     * 根据用户ID和状态查询收藏列表
     */
    List<WfFavoritePO> selectByUserIdAndStatus(
            @Param("userId") String userId,
            @Param("status") String status);

    /**
     * 根据用户ID和文件夹查询收藏列表
     */
    List<WfFavoritePO> selectByUserIdAndFolder(
            @Param("userId") String userId,
            @Param("folderName") String folderName,
            @Param("status") String status);

    /**
     * 查询用户收藏的特定目标
     */
    WfFavoritePO selectByUserAndTarget(
            @Param("userId") String userId,
            @Param("favoriteType") String favoriteType,
            @Param("procKey") String procKey,
            @Param("instId") String instId,
            @Param("status") String status);

    /**
     * 根据收藏ID查询
     */
    WfFavoritePO selectByFavoriteId(@Param("favoriteId") String favoriteId);

    /**
     * 收藏并发保护（P2-9）：取 PostgreSQL 事务级咨询锁，语义同
     * {@code WfSubscribeMapper#lockSubscribeKey}，锁在事务结束时自动释放。
     */
    @Select("SELECT pg_advisory_xact_lock(#{lockKey}::bigint)")
    void lockFavoriteKey(@Param("lockKey") long lockKey);

    /**
     * 查询用户收藏夹名称列表
     */
    List<String> selectFolderNamesByUserId(@Param("userId") String userId);

    /**
     * 按文件夹分组查询收藏列表
     */
    List<WfFavoritePO> selectFolderGroupByUserId(@Param("userId") String userId);

    /**
     * 物理删除：根据 procKey 删除该流程所有收藏记录
     * 用于彻底删除（authenticDeleteModel）时级联清理
     */
    @Delete("DELETE FROM fe_wf_favorite WHERE proc_key = #{procKey}")
    int deleteByProcKey(@Param("procKey") String procKey);
}
