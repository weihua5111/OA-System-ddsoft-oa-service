package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaTaskPO;

import java.util.List;
import java.util.Map;

/**
 * OA任务Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaTaskMapper extends BaseMapper<OaTaskPO> {

    /**
     * 分页查询任务列表
     */
    IPage<OaTaskPO> selectTaskPage(Page<?> page,
                                    @Param("keyword") String keyword,
                                    @Param("status") Integer status,
                                    @Param("priority") Integer priority,
                                    @Param("joinType") String joinType,
                                    @Param("searchUsers") List<String> searchUsers,
                                    @Param("nodeId") String nodeId,
                                    @Param("projectId") String projectId,
                                    @Param("userId") String userId);

    /**
     * 统计任务数量
     */
    Map<String, Object> selectTaskCountStat(@Param("userId") String userId,
                                            @Param("searchType") String searchType,
                                            @Param("priority") Integer priority,
                                            @Param("joinType") String joinType,
                                            @Param("title") String title,
                                            @Param("searchUsers") List<String> searchUsers);

    /**
     * 根据ID查询任务详情
     */
    OaTaskPO selectTaskDetailById(@Param("id") String id);

    /**
     * 生成任务流水号
     */
    String selectTaskSerialNo();

    /**
     * 更新任务状态
     */
    int updateTaskStatus(@Param("id") String id, @Param("status") Integer status);

    /**
     * 逻辑删除任务
     */
    int deleteTaskByLogic(@Param("id") String id);
}
