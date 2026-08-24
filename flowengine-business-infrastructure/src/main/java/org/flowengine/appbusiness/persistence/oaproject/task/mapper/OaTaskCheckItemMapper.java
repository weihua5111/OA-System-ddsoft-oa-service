package org.flowengine.appbusiness.persistence.oaproject.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.appbusiness.persistence.oaproject.task.po.OaTaskCheckItemPO;

import java.util.List;

/**
 * OA任务检查项Mapper接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaTaskCheckItemMapper extends BaseMapper<OaTaskCheckItemPO> {

    /**
     * 根据任务ID查询检查项清单
     */
    List<OaTaskCheckItemPO> selectByTaskId(@Param("taskId") Long taskId);

    /**
     * 根据任务ID统计检查项数量
     */
    Long countByTaskId(@Param("taskId") Long taskId);

    /**
     * 统计已完成数量
     */
    Long countCheckedByTaskId(@Param("taskId") Long taskId);

    /**
     * 切换检查项状态
     */
    int toggleCheckStatus(@Param("id") Long id, @Param("isChecked") Integer isChecked);

    /**
     * 批量更新排序
     */
    int batchUpdateSort(@Param("items") List<OaTaskCheckItemPO> items);

    /**
     * 批量删除检查项
     */
    int batchDeleteByTaskId(@Param("taskId") Long taskId);
}
