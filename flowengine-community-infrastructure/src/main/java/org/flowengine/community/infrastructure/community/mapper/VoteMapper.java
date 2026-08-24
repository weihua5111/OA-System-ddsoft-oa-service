package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.VotePO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 投票Mapper
 *
 * 高性能设计：
 * - SQL分页（禁止内存分页）
 * - 原子更新操作
 * - 复合索引优化
 * 
 * 注意：部分方法使用 XML 定义以获得更好的 SQL 支持
 */
@Mapper
public interface VoteMapper extends BaseMapper<VotePO> {

    // ==================== 投票分页查询 ====================

    /**
     * 分页查询投票列表（使用 XML 定义）
     *
     * @param keyword 关键词搜索
     * @param state 投票状态
     * @param offset 偏移量
     * @param limit 每页条数
     * @return 投票列表
     */
    List<Map<String, Object>> selectVoteList(
            @Param("keyword") String keyword,
            @Param("state") Integer state,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 查询投票列表总数（使用 XML 定义）
     *
     * @param keyword 关键词搜索
     * @param state 投票状态
     * @return 总数
     */
    int selectVoteListCount(
            @Param("keyword") String keyword,
            @Param("state") Integer state);

    // ==================== 我的投票查询 ====================

    /**
     * 查询我参与的投票列表（待投票）（使用 XML 定义）
     */
    List<Map<String, Object>> selectMyParticipateVote(
            @Param("userId") String userId,
            @Param("keyword") String keyword,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 统计我参与的投票数量（使用 XML 定义）
     */
    int countMyParticipateVote(@Param("userId") String userId);

    /**
     * 统计我参与的投票数量（带关键词）（使用 XML 定义）
     */
    int countMyParticipateVoteByKeyword(
            @Param("userId") String userId,
            @Param("keyword") String keyword);

    /**
     * 查询我已参与的投票列表（使用 XML 定义）
     */
    List<Map<String, Object>> selectMyAlreadyParticipateVote(
            @Param("userId") String userId,
            @Param("keyword") String keyword,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 统计我已参与的投票数量（使用 XML 定义）
     */
    int countMyAlreadyParticipateVote(@Param("userId") String userId);

    /**
     * 统计我已参与的投票数量（带关键词）（使用 XML 定义）
     */
    int countMyAlreadyParticipateVoteByKeyword(
            @Param("userId") String userId,
            @Param("keyword") String keyword);

    /**
     * 查询我发起的投票列表（使用 XML 定义）
     */
    List<Map<String, Object>> selectMyCreateVote(
            @Param("userId") String userId,
            @Param("keyword") String keyword,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 统计我发起的投票数量（使用 XML 定义）
     */
    int countMyCreateVote(@Param("userId") String userId);

    /**
     * 统计我发起的投票数量（带关键词）（使用 XML 定义）
     */
    int countMyCreateVoteByKeyword(
            @Param("userId") String userId,
            @Param("keyword") String keyword);

    // ==================== 首页投票查询 ====================

    /**
     * 首页我参与的投票列表（使用 XML 定义）
     */
    List<Map<String, Object>> selectHomeMyParticipate(
            @Param("userId") String userId,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 首页我参与的投票总数（使用 XML 定义）
     */
    int countHomeMyParticipate(@Param("userId") String userId);

    /**
     * 首页我发起的投票列表（使用 XML 定义）
     */
    List<Map<String, Object>> selectHomeMyCreate(
            @Param("userId") String userId,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 首页我发起的投票总数（使用 XML 定义）
     */
    int countHomeMyCreate(@Param("userId") String userId);

    // ==================== 活动管理 ====================

    /**
     * 查询正在进行的投票（使用 XML 定义）
     *
     * @param now 当前时间
     * @return 进行中的投票列表
     */
    List<Map<String, Object>> selectActiveVotes(@Param("now") LocalDateTime now);

    /**
     * 更新所有已到达开始时间的投票状态为已开始
     */
    int updateAllStartVote();

    /**
     * 更新所有已到达结束时间的投票状态为已结束
     */
    int updateAllEndVote();

    // ==================== 原子操作（使用 XML 定义） ====================

    /**
     * 原子递增投票人数
     *
     * @param id 投票ID
     * @return 更新行数
     */
    int incrementVoteCount(@Param("id") Long id);

    /**
     * 原子递增报名人数
     *
     * @param id 投票ID
     * @return 更新行数
     */
    int incrementParticipants(@Param("id") Long id);

    /**
     * 原子递减报名人数
     *
     * @param id 投票ID
     * @return 更新行数
     */
    int decrementParticipants(@Param("id") Long id);

    /**
     * 更新投票状态
     *
     * @param id 投票ID
     * @param state 新状态
     * @return 更新行数
     */
    int updateVoteState(@Param("id") Long id, @Param("state") Integer state);

    /**
     * 统计投票数量
     *
     * @param state 投票状态（可选）
     * @return 数量
     */
    int selectVoteCount(@Param("state") Integer state);
}
