package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.oaproject.task.infrastructure.persistence.OaTaskCheckItemPO;

import java.util.List;

/**
 * OA任务检查项Mapper接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaTaskCheckItemMapper extends BaseMapper<OaTaskCheckItemPO> {

    List<OaTaskCheckItemPO> selectByTaskId(@Param("taskId") Long taskId);

    Long countByTaskId(@Param("taskId") Long taskId);

    Long countCheckedByTaskId(@Param("taskId") Long taskId);
}
