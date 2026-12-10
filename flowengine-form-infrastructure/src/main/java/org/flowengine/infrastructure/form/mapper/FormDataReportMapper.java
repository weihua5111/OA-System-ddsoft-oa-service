package org.flowengine.infrastructure.form.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 表单数据报表 Mapper 接口
 */
@Mapper
public interface FormDataReportMapper {

    /**
     * 查询表单数据报表列表（全部）
     */
    List<Map<String, Object>> formDataReportListAll(@Param("formName") String formName,
                                                     @Param("personResponsible") String personResponsible,
                                                     @Param("formGroupId") String formGroupId,
                                                     @Param("responsibleDepartment") String responsibleDepartment,
                                                     @Param("riskWarning") String riskWarning,
                                                     @Param("offset") int offset,
                                                     @Param("limit") int limit);

    /**
     * 查询表单数据报表列表（关注）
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
     * 查询表单数据报表总数（全部）
     */
    Integer formDataReportListAllCount(@Param("formName") String formName,
                                        @Param("personResponsible") String personResponsible,
                                        @Param("formGroupId") String formGroupId,
                                        @Param("responsibleDepartment") String responsibleDepartment,
                                        @Param("riskWarning") String riskWarning);

    /**
     * 查询表单数据报表总数（关注）
     */
    Integer formDataReportListByUserCount(@Param("userId") String userId,
                                          @Param("formName") String formName,
                                          @Param("personResponsible") String personResponsible,
                                          @Param("formGroupId") String formGroupId,
                                          @Param("responsibleDepartment") String responsibleDepartment,
                                          @Param("riskWarning") String riskWarning);

    /**
     * 根据表单ID查询报表列表
     */
    List<Map<String, Object>> formDataReportListByFormId(@Param("userId") String userId,
                                                          @Param("formId") Integer formId);






}
