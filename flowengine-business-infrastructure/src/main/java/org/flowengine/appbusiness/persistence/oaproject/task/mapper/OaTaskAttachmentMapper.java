package org.flowengine.appbusiness.persistence.oaproject.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.appbusiness.persistence.oaproject.task.po.OaTaskAttachmentPO;

import java.util.List;

/**
 * OA任务附件Mapper接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaTaskAttachmentMapper extends BaseMapper<OaTaskAttachmentPO> {

    /**
     * 根据任务ID查询附件列表
     */
    List<OaTaskAttachmentPO> selectByTaskId(@Param("taskId") Long taskId);

    /**
     * 根据任务ID批量查询
     */
    List<OaTaskAttachmentPO> selectByTaskIds(@Param("taskIds") List<Long> taskIds);

    /**
     * 统计任务的附件数
     */
    Long countByTaskId(@Param("taskId") Long taskId);

    /**
     * 批量删除任务附件
     */
    int batchDeleteByTaskId(@Param("taskId") Long taskId);

    /**
     * 批量删除附件
     */
    int batchDeleteByIds(@Param("ids") List<Long> ids);
}
