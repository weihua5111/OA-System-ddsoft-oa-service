package org.flowengine.infrastructure.form.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.form.persistence.FormDesignPO;

import java.util.List;
import java.util.Map;

/**
 * 20260328-陈伟华-表单设计 Mapper 接口
 */
@Mapper
public interface FormDesignMapper extends BaseMapper<FormDesignPO> {

    /**
     * 20260328-陈伟华-根据ID查询表单
     */
    FormDesignPO selectByFormId(@Param("formId") Integer formId);

    /**
     * 20260328-陈伟华-查看历史版本
     */
    List<FormDesignPO> selectVersionHistory(@Param("formId") Integer formId);

    /**
     * 20260328-陈伟华-获取表单的所有版本号
     */
    List<String> selectFormVersionList(@Param("formId") Integer formId);

    /**
     * 20260328-陈伟华-统计某分类下的表单数量
     */
    Integer countByFormGroup(@Param("formGroup") String formGroup);

    /**
     * 20260328-陈伟华-统计某用户关注的某分类下的表单数量
     */
    Integer countByFormGroupForUser(@Param("formGroup") String formGroup, @Param("userId") String userId);

    /**
     * 20260328-陈伟华-查询表单列表（分页，支持关注筛选）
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
     * 20260328-陈伟华-统计表单列表数量（分页，支持关注筛选）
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
     * 20260605-查询数据库中符合表单数据表名模式的所有表
     */
    List<String> selectFormDataTables(@Param("tableNamePattern") String tableNamePattern);

    /**
     * 20260605-查询指定表中的列是否存在
     */
    List<String> selectTableColumns(@Param("tableName") String tableName, @Param("columnName") String columnName);

    /**
     * 20260605-执行原生SQL查询(用于组成分析)
     */
    List<Map<String, Object>> selectFormDataTablesBySql(@Param("sql") String sql);
}
