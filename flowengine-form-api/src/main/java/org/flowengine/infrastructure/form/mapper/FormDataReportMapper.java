package org.flowengine.infrastructure.form.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 20260328-陈伟华-表单数据报表 Mapper 接口
 */
@Mapper
public interface FormDataReportMapper {

    /**
     * 20260328-陈伟华-查询表单数据报表列表（全部）
     */
    List<Map<String, Object>> formDataReportListAll(@Param("formName") String formName,
                                                     @Param("personResponsible") String personResponsible,
                                                     @Param("formGroupId") String formGroupId,
                                                     @Param("responsibleDepartment") String responsibleDepartment,
                                                     @Param("riskWarning") String riskWarning,
                                                     @Param("offset") int offset,
                                                     @Param("limit") int limit);

    /**
     * 20260328-陈伟华-查询表单数据报表列表（关注）
     */
    List<Map<String, Object>> formDataReportListByUser(@Param("userId") String userId,
                                                       @Param("formName") String formName,
                                                       @Param("personResponsible") String personResponsible,
                                                       @Param("formGroupId") String formGroupId,
                                                       @Param("responsibleDepartment") String responsibleDepartment,
                                                       @Param("riskWarning") String riskWarning,
                                                       @Param("offset") int offset,
                                                       @Param("limit") int limit);

    /**
     * 20260328-陈伟华-查询表单数据报表总数（全部）
     */
    Integer formDataReportListAllCount(@Param("formName") String formName,
                                        @Param("personResponsible") String personResponsible,
                                        @Param("formGroupId") String formGroupId,
                                        @Param("responsibleDepartment") String responsibleDepartment,
                                        @Param("riskWarning") String riskWarning);

    /**
     * 20260328-陈伟华-查询表单数据报表总数（关注）
     */
    Integer formDataReportListByUserCount(@Param("userId") String userId,
                                          @Param("formName") String formName,
                                          @Param("personResponsible") String personResponsible,
                                          @Param("formGroupId") String formGroupId,
                                          @Param("responsibleDepartment") String responsibleDepartment,
                                          @Param("riskWarning") String riskWarning);

    /**
     * 20260328-陈伟华-根据表单ID查询报表列表
     */
    List<Map<String, Object>> formDataReportListByFormId(@Param("userId") String userId,
                                                          @Param("formId") Integer formId);

    /**
     * 20260328-陈伟华-查询表单明细数据
     */
    List<Map<String, Object>> findFormDetailData(@Param("formId") Integer formId,
                                                  @Param("tableName") String tableName,
                                                  @Param("userId") String userId,
                                                  @Param("deptId") String deptId,
                                                  @Param("startTime") String startTime,
                                                  @Param("endTime") String endTime);

    /**
     * 20260328-陈伟华-查询表单字段数据（用于仪表盘）
     */
    Map<String, Object> findFormFieldData(@Param("formId") Integer formId,
                                           @Param("tableName") String tableName,
                                           @Param("fieldName") String fieldName,
                                           @Param("userId") String userId,
                                           @Param("deptId") String deptId,
                                           @Param("startTime") String startTime,
                                           @Param("endTime") String endTime);

    /**
     * 20260328-陈伟华-查询表单字段统计数据（累计、当期、同比、环比）
     */
    Map<String, Object> findFormFieldStatistics(@Param("formId") Integer formId,
                                                  @Param("tableName") String tableName,
                                                  @Param("fieldName") String fieldName,
                                                  @Param("userId") String userId,
                                                  @Param("deptId") String deptId,
                                                  @Param("startTime") String startTime,
                                                  @Param("endTime") String endTime,
                                                  @Param("periodType") String periodType);

    /**
     * 20260328-陈伟华-查询仪表盘数据
     */
    List<Map<String, Object>> findDashboardData(@Param("formId") Integer formId,
                                                 @Param("tableName") String tableName,
                                                 @Param("fieldName") String fieldName,
                                                 @Param("userId") String userId,
                                                 @Param("deptId") String deptId,
                                                 @Param("periodType") String periodType,
                                                 @Param("limit") int limit);

    /**
     * 20260328-陈伟华-查询组成分析数据
     */
    List<Map<String, Object>> findComposeAnalysisData(@Param("formId") Integer formId,
                                                       @Param("tableName") String tableName,
                                                       @Param("fieldName") String fieldName,
                                                       @Param("deptId") String deptId,
                                                       @Param("startTime") String startTime,
                                                       @Param("endTime") String endTime,
                                                       @Param("composeType") Integer composeType,
                                                       @Param("specifyData") String specifyData);

    /**
     * 20260328-陈伟华-查询关联指标数据
     */
    List<Map<String, Object>> findRelevanceData(@Param("formId") Integer formId,
                                                  @Param("userId") String userId);
}
