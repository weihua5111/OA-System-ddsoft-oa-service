package org.flowengine.appbusiness.persistence.oaproject.task.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;
import org.flowengine.appbusiness.persistence.oaproject.task.po.FeTaskTagPO;

import java.util.List;

/**
 * OA任务-标签关联 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface FeTaskTagMapper extends BaseMapperPlus<FeTaskTagPO, FeTaskTagPO> {

    /**
     * 根据任务ID查询所有标签
     *
     * @param taskId 任务ID
     * @return 标签列表
     */
    default List<FeTaskTagPO> selectByTaskId(Long taskId) {
        return selectList(
            new LambdaQueryWrapper<FeTaskTagPO>()
                .eq(FeTaskTagPO::getTaskId, taskId)
                .orderByAsc(FeTaskTagPO::getId)
        );
    }

    /**
     * 根据任务ID列表批量查询标签
     *
     * @param taskIds 任务ID列表
     * @return 标签列表
     */
    default List<FeTaskTagPO> selectByTaskIds(@Param("taskIds") List<Long> taskIds) {
        return selectList(
            new LambdaQueryWrapper<FeTaskTagPO>()
                .in(FeTaskTagPO::getTaskId, taskIds)
                .orderByAsc(FeTaskTagPO::getTaskId, FeTaskTagPO::getId)
        );
    }

    /**
     * 根据标签名称查询关联的任务ID列表
     *
     * @param tagName 标签名称
     * @return 任务ID列表
     */
    @Select("SELECT task_id FROM fe_task_tag WHERE tag_name = #{tagName}")
    List<Long> selectTaskIdsByTagName(@Param("tagName") String tagName);

    /**
     * 根据任务ID删除所有标签关联
     *
     * @param taskId 任务ID
     * @return 删除数量
     */
    int deleteByTaskId(@Param("taskId") Long taskId);

    /**
     * 统计每个标签关联的任务数量
     *
     * @param page 分页
     * @return 标签名 + 任务数量
     */
    @Select("SELECT tag_name, COUNT(*) as task_count FROM fe_task_tag GROUP BY tag_name ORDER BY task_count DESC")
    Page<FeTaskTagPO> selectTagStats(Page<FeTaskTagPO> page);
}
