package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaTaskCheckListPO;

import java.util.List;

/**
 * OA任务检查清单Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaTaskCheckListMapper extends BaseMapper<OaTaskCheckListPO> {

    /**
     * 查询任务检查清单
     */
    List<OaTaskCheckListPO> selectCheckListByTaskId(@Param("taskId") String taskId);

    /**
     * 分页查询任务检查清单
     */
    IPage<OaTaskCheckListPO> selectCheckListPage(Page<?> page, @Param("taskId") String taskId);

    /**
     * 根据ID查询检查项
     */
    OaTaskCheckListPO selectCheckItemById(@Param("id") String id);

    /**
     * 统计检查项完成情况
     */
    java.util.Map<String, Object> countCheckProgress(@Param("taskId") String taskId);

    /**
     * 批量更新检查项
     */
    int batchUpdateCheckItems(@Param("list") List<OaTaskCheckListPO> list);

    /**
     * 获取下一个排序号
     */
    Integer selectNextSort(@Param("taskId") String taskId);
}
