package org.flowengine.infrastructure.report.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.infrastructure.report.persistence.po.ReportDesignPO;

/**
 * 报表设计 Mapper 接口
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Mapper
public interface ReportDesignMapper extends BaseMapper<ReportDesignPO> {

    /**
     * 分页查询报表列表
     */
    IPage<ReportDesignPO> selectByPage(Page<ReportDesignPO> page,
                                       @Param("categoryId") Long categoryId,
                                       @Param("keyword") String keyword,
                                       @Param("status") String status);

    /**
     * 根据报表编码查询
     */
    @Select("SELECT * FROM fe_report_design WHERE report_code = #{reportCode} AND del_flag = false")
    ReportDesignPO selectByCode(@Param("reportCode") String reportCode);

    /**
     * 根据报表名称查询
     */
    @Select("SELECT * FROM fe_report_design WHERE report_name = #{reportName} AND del_flag = false")
    ReportDesignPO selectByName(@Param("reportName") String reportName);

    /**
     * 检查报表名称是否存在
     */
    @Select("SELECT COUNT(1) FROM fe_report_design WHERE report_name = #{reportName} AND del_flag = false AND report_id != #{excludeId}")
    int existsByName(@Param("reportName") String reportName, @Param("excludeId") Long excludeId);

    /**
     * 检查报表编码是否存在
     */
    @Select("SELECT COUNT(1) FROM fe_report_design WHERE report_code = #{reportCode} AND del_flag = false AND report_id != #{excludeId}")
    int existsByCode(@Param("reportCode") String reportCode, @Param("excludeId") Long excludeId);

    /**
     * 统计分类下的报表数量
     */
    @Select("SELECT COUNT(1) FROM fe_report_design WHERE category_id = #{categoryId} AND del_flag = false")
    long countByCategoryId(@Param("categoryId") Long categoryId);

    /**
     * 查询公开报表列表
     */
    IPage<ReportDesignPO> selectPublicReports(Page<ReportDesignPO> page);

    /**
     * 查询用户创建的报表列表
     */
    IPage<ReportDesignPO> selectByCreateBy(Page<ReportDesignPO> page, @Param("createBy") Long createBy);
}