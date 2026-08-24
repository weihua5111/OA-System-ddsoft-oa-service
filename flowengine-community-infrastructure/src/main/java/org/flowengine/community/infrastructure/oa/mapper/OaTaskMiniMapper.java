package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaTaskPO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * OA任务Mini Mapper (扩展基础Mapper实现taskMini高级查询)
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaTaskMiniMapper extends BaseMapper<OaTaskPO> {

    /**
     * 待办任务列表(带分页)
     * 对应j前端: /querytasklist
     */
    IPage<OaTaskPO> selectTaskMiniPage(Page<?> page,
                                       @Param("keyword") String keyword,
                                       @Param("status") Integer status,
                                       @Param("priority") Integer priority,
                                       @Param("relatedType") String relatedType,
                                       @Param("type") String type,
                                       @Param("label") String label,
                                       @Param("projectId") String projectId,
                                       @Param("beginCreateDate") LocalDateTime beginCreateDate,
                                       @Param("endCreateDate") LocalDateTime endCreateDate,
                                       @Param("beginDeadline") LocalDateTime beginDeadline,
                                       @Param("endDeadline") LocalDateTime endDeadline,
                                       @Param("userId") String userId);

    /**
     * 待办任务列表(不分页)
     * 对应j前端: /querytasklistall
     */
    List<OaTaskPO> selectTaskMiniList(@Param("keyword") String keyword,
                                       @Param("status") Integer status,
                                       @Param("priority") Integer priority,
                                       @Param("relatedType") String relatedType,
                                       @Param("type") String type,
                                       @Param("label") String label,
                                       @Param("projectId") String projectId,
                                       @Param("beginCreateDate") LocalDateTime beginCreateDate,
                                       @Param("endCreateDate") LocalDateTime endCreateDate,
                                       @Param("beginDeadline") LocalDateTime beginDeadline,
                                       @Param("endDeadline") LocalDateTime endDeadline,
                                       @Param("userId") String userId);

    /**
     * 周工作视图任务列表(不分页)
     * 对应j前端: /queryWeeklyView
     */
    List<OaTaskPO> selectWeeklyView(@Param("relatedType") String relatedType,
                                    @Param("status") Integer status,
                                    @Param("beginDate") LocalDateTime beginDate,
                                    @Param("endDate") LocalDateTime endDate,
                                    @Param("userId") String userId);

    /**
     * 日历视图任务列表
     * 对应j前端: /queryCalendarView
     */
    List<OaTaskPO> selectCalendarView(@Param("relatedType") String relatedType,
                                      @Param("beginDate") LocalDateTime beginDate,
                                      @Param("endDate") LocalDateTime endDate,
                                      @Param("userId") String userId);

    /**
     * 日历统计数量
     * 对应j前端: /calendarCount
     */
    int selectCalendarCount(@Param("beginCreateDate") LocalDateTime beginCreateDate,
                             @Param("endCreateDate") LocalDateTime endCreateDate,
                             @Param("userId") String userId);

    /**
     * 任务角标统计
     * 对应j前端: /count/stat -> 角标数据
     */
    Map<String, Object> selectMiniCountStat(@Param("relatedType") String relatedType,
                                            @Param("userId") String userId);

    /**
     * 收藏任务列表
     * 对应j前端: /search_favorites
     */
    List<OaTaskPO> selectFavoriteTasks(@Param("userId") String userId,
                                       @Param("keyword") String keyword);

    /**
     * 任务树查询
     * 对应j前端: /gettree
     */
    List<Map<String, Object>> selectTaskTree();

    /**
     * 获取任务角标统计(多个状态)
     * 对应j前端: /count/stat -> 返回多种统计
     */
    Map<String, Object> selectTaskMiniCountByStatus(@Param("userId") String userId,
                                                     @Param("searchType") String searchType);

    /**
     * 查询任务日志列表
     * 对应j前端: /mini/log/list
     */
    List<Map<String, Object>> selectTaskMiniLogList(@Param("taskId") String taskId,
                                                     @Param("userId") String userId,
                                                     @Param("pageNo") int pageNo,
                                                     @Param("pageSize") int pageSize);

    /**
     * 更新任务收藏状态
     */
    int updateFavoriteStatus(@Param("id") String id, @Param("favFlag") Integer favFlag);

    /**
     * 更新任务订阅状态
     */
    int updateSubscribeStatus(@Param("id") String id, @Param("subscribeFlag") Integer subscribeFlag);

    /**
     * 插入收藏记录
     */
    int insertFavorite(@Param("taskId") String taskId, @Param("userId") String userId);

    /**
     * 删除收藏记录
     */
    int deleteFavorite(@Param("taskId") String taskId, @Param("userId") String userId);

    /**
     * 插入订阅记录
     */
    int insertSubscribe(@Param("taskId") String taskId, @Param("userId") String userId);

    /**
     * 删除订阅记录
     */
    int deleteSubscribe(@Param("taskId") String taskId, @Param("userId") String userId);

    /**
     * 批量插入任务参与人
     */
    int batchInsertTaskMember(@Param("taskId") String taskId,
                              @Param("userIds") String userIds,
                              @Param("type") String type,
                              @Param("userId") String userId);

    /**
     * 删除任务参与人
     */
    int deleteTaskMember(@Param("taskId") String taskId,
                         @Param("memberUserId") String memberUserId);

    /**
     * 更新任务前置任务
     */
    int updateTaskPredecessor(@Param("id") String id, @Param("predecessorId") String predecessorId);

    /**
     * 更新任务后置任务
     */
    int updateTaskSuccessor(@Param("id") String id, @Param("successorId") String successorId);

    /**
     * 更新任务父子关系
     */
    int updateTaskParent(@Param("id") String id, @Param("parentId") String parentId);

    /**
     * 插入前后置关系
     */
    int insertTaskRelation(@Param("taskId") String taskId,
                            @Param("relatedId") String relatedId,
                            @Param("relatedType") String relatedType);

    /**
     * 删除前后置关系
     */
    int deleteTaskRelation(@Param("taskId") String taskId,
                            @Param("relatedId") String relatedId,
                            @Param("relatedType") String relatedType);

    // ========== 辅助查询方法 ==========

    /**
     * 检查任务是否已被指定用户收藏
     */
    int countFavoriteByTaskAndUser(@Param("taskId") String taskId, @Param("userId") String userId);

    /**
     * 检查任务是否还有其他收藏记录
     */
    int countFavoriteByTask(@Param("taskId") String taskId);

    /**
     * 检查任务是否已被指定用户订阅
     */
    int countSubscribeByTaskAndUser(@Param("taskId") String taskId, @Param("userId") String userId);

    /**
     * 检查任务是否还有其他订阅记录
     */
    int countSubscribeByTask(@Param("taskId") String taskId);
}
