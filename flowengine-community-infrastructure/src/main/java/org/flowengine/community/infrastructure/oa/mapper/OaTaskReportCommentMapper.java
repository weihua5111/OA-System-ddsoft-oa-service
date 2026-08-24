package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaTaskReportCommentPO;

import java.util.List;

/**
 * OA任务汇报评论Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaTaskReportCommentMapper extends BaseMapper<OaTaskReportCommentPO> {

    /**
     * 分页查询汇报评论列表
     */
    IPage<OaTaskReportCommentPO> selectReportCommentPage(Page<?> page, @Param("reportId") String reportId);

    /**
     * 查询汇报评论列表(不分页)
     */
    List<OaTaskReportCommentPO> selectReportCommentList(@Param("reportId") String reportId);

    /**
     * 查询顶级评论(无父评论)
     */
    List<OaTaskReportCommentPO> selectTopLevelComments(@Param("reportId") String reportId);

    /**
     * 根据父ID查询回复
     */
    List<OaTaskReportCommentPO> selectRepliesByParentId(@Param("parentId") String parentId);

    /**
     * 统计评论数量
     */
    int countComments(@Param("reportId") String reportId);
}
