package org.flowengine.infrastructure.form.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.form.persistence.FormDesignPO;

import java.util.List;
import java.util.Map;

/**
 * 表单设计 Mapper 接口
 */
@Mapper
public interface FormDesignMapper extends BaseMapper<FormDesignPO> {

    /**
     * 根据ID查询表单
     */
    FormDesignPO selectByFormId(@Param("formId") Integer formId);

    /**
     * 查看历史版本
     */
    List<FormDesignPO> selectVersionHistory(@Param("formId") Integer formId);

    /**
     * 获取表单的所有版本号
     */
    List<String> selectFormVersionList(@Param("formId") Integer formId);

    /**
     * 统计某分类下的表单数量
     */
    Integer countByFormGroup(@Param("formGroup") String formGroup);

    /**
     * 统计某用户关注的某分类下的表单数量
     */
    Integer countByFormGroupForUser(@Param("formGroup") String formGroup, @Param("userId") String userId);

    /**
     * 查询表单列表（分页，支持关注筛选）
     */
    List<FormDesignPO> selectFormListWithFollow(@Param("userId") String userId,
                                                 @Param("formName") String formName,
                                                 @Param("formGroup") String formGroup,
                                                 @Param("description") String description,
                                                 @Param("type") Integer type,
                                                 @Param("riskWarning") String riskWarning,
                                                 @Param("personResponsible") String personResponsible,
                                                 @Param("responsibleDepartment") String responsibleDepartment,
                                                 @Param("orderBy") String orderBy,
                                                 @Param("offset") Integer offset,
                                                 @Param("limit") Integer limit);

    /**
     * 统计表单列表数量（分页，支持关注筛选）
     */
    Integer countFormListWithFollow(@Param("userId") String userId,
                                     @Param("formName") String formName,
                                     @Param("formGroup") String formGroup,
                                     @Param("description") String description,
                                     @Param("type") Integer type,
                                     @Param("riskWarning") String riskWarning,
                                     @Param("personResponsible") String personResponsible,
                                     @Param("responsibleDepartment") String responsibleDepartment);

    /**
     * 查某表单某版本已登记的物理数据表。
     *
     * <p>数据来自权威登记表 {@code fe_frm_physical_table}，不是按表名前缀猜：
     * 原先用 {@code LIKE 'form_data_%'} 匹配，而该前缀在库里一张表都没有，报表恒返回空。
     */
    List<String> selectFormDataTables(@Param("formKey") String formKey,
                                      @Param("formVersion") Integer formVersion);

    /**
     */
    List<String> selectTableColumns(@Param("tableName") String tableName, @Param("columnName") String columnName);

    /**
     * 02）：表单明细数据参数化查询。
     * 取代原 selectFormDataTablesBySql(${sql}) 原生 SQL 透传。
     * tables/selectFields 必须是服务端白名单校验过的标识符（见 FormDataReportApplicationServiceImpl
     * 的 TABLE_NAME_PATTERN / FIELD_NAME_PATTERN 校验）；
     * userId/deptId/startTime/endTime 全部走 #{} 预编译；period 为数据周期（year/season/month/week/day）。
     */
    List<Map<String, Object>> selectFormDetailData(@Param("tables") List<String> tables,
                                                   @Param("selectFields") String selectFields,
                                                   @Param("userId") String userId,
                                                   @Param("deptId") String deptId,
                                                   @Param("startTime") String startTime,
                                                   @Param("endTime") String endTime,
                                                   @Param("period") String period);

    /**
     * 02）：组成分析参数化查询，取代原生 SQL 透传。
     * field/tables 必须是服务端白名单校验过的标识符；specifyDataList 走 #{} 预编译。
     */
    List<Map<String, Object>> selectFormCompositionData(@Param("tables") List<String> tables,
                                                        @Param("field") String field,
                                                        @Param("userId") String userId,
                                                        @Param("deptId") String deptId,
                                                        @Param("startTime") String startTime,
                                                        @Param("endTime") String endTime,
                                                        @Param("period") String period,
                                                        @Param("specifyDataList") List<String> specifyDataList);
}
