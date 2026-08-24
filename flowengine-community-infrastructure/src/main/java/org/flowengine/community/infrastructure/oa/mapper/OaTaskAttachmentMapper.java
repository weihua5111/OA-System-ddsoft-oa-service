package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaTaskAttachmentPO;

import java.util.List;

/**
 * OA任务附件Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaTaskAttachmentMapper extends BaseMapper<OaTaskAttachmentPO> {

    /**
     * 分页查询任务附件列表
     */
    IPage<OaTaskAttachmentPO> selectTaskAttachmentPage(Page<?> page, @Param("taskId") String taskId);

    /**
     * 查询任务附件列表
     */
    List<OaTaskAttachmentPO> selectTaskAttachmentList(@Param("taskId") String taskId);

    /**
     * 根据ID查询附件详情
     */
    OaTaskAttachmentPO selectAttachmentDetail(@Param("id") String id);

    /**
     * 批量删除附件
     */
    int batchDeleteAttachments(@Param("ids") List<String> ids);

    /**
     * 统计附件数量
     */
    int countAttachments(@Param("taskId") String taskId);
}
