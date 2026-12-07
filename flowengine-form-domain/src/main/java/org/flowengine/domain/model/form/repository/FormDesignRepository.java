package org.flowengine.domain.model.form.repository;

import org.flowengine.domain.model.form.aggregate.FormDesign;
import org.flowengine.domain.model.form.aggregate.FormDesignGroup;
import org.flowengine.domain.model.form.vo.FormDesignWarningVO;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 表单设计仓储接口
 */
public interface FormDesignRepository {

    // ==================== 基础 CRUD ====================

    Optional<FormDesign> findById(Integer formId);

    FormDesign save(FormDesign formDesign);

    boolean deleteByIds(Integer[] formIds);

    /**
     * 物理删除单条表单（内部用于批量删除等）
     */
    boolean deleteById(Integer formId);

    List<FormDesign> findAll(FormDesign query);

    Integer countByFormGroupForUser(String formGroup, String userId);

    // ==================== 表单内容 ====================

    int countContentByFormIdAndVersion(Integer formId, Integer version);

    int countContentByFormId(Integer formId);

    Optional<org.flowengine.domain.model.form.aggregate.FormDesignContent> findContentByFormIdAndVersion(Integer formId, Integer version);

    Optional<org.flowengine.domain.model.form.aggregate.FormDesignContent> findContentByFormId(Integer formId);

    /**
     * 获取表单内容JSON字符串
     */
    String getFormContent(Integer formId, Integer version);

    org.flowengine.domain.model.form.aggregate.FormDesignContent saveContent(org.flowengine.domain.model.form.aggregate.FormDesignContent content);

    boolean deleteContent(Integer formId, Integer version);

    boolean deleteContentByFormId(Integer formId);

    List<String> selectFormVersionList(Integer formId);

    // ==================== 表单分类 ====================

    Optional<org.flowengine.domain.model.form.aggregate.FormDesignGroup> findGroupById(String id);

    org.flowengine.domain.model.form.aggregate.FormDesignGroup saveGroup(org.flowengine.domain.model.form.aggregate.FormDesignGroup group);

    List<org.flowengine.domain.model.form.aggregate.FormDesignGroup> findAllGroups(org.flowengine.domain.model.form.aggregate.FormDesignGroup query);

    List<FormDesignGroup> findGroupTree();

    List<FormDesignGroup> findGroupTreeIndex();

    List<FormDesignGroup> findGroupTreeByUserId(String userId);

    List<FormDesignGroup> findAllChildrenList(String parentIds);

    void updateChildrenParentInfo(String id, String newParentIds, String newParentNames);

    boolean deleteGroup(String... ids);

    void deleteChildren(String parentChain);

    Integer countByFormGroup(String formGroup);

    // ==================== 字段版本 ====================

    org.flowengine.domain.model.form.aggregate.FormFieldVersion saveFieldVersion(org.flowengine.domain.model.form.aggregate.FormFieldVersion version);

    List<org.flowengine.domain.model.form.aggregate.FormFieldVersion> findFieldVersionsByFormId(String formId);

    boolean deleteFieldVersion(String id);

    // ==================== 报表功能 ====================

    /**
     * 查询表单数据报表列表（全部）
     */
    List<FormDesign> formDataReportListAll(String formName, String personResponsible, String formGroupId,
                                           String responsibleDepartment, String riskWarning, int pageNo, int pageSize);

    /**
     * 查询表单数据报表列表（关注）
     */
    List<FormDesign> formDataReportListByUser(String userId, String formName, String personResponsible,
                                              String formGroupId, String responsibleDepartment, String riskWarning,
                                              int pageNo, int pageSize);

    /**
     * 查询表单数据报表总数（全部）
     */
    Integer formDataReportListAllCount(String formName, String personResponsible, String formGroupId,
                                       String responsibleDepartment, String riskWarning);

    /**
     * 查询表单数据报表总数（关注）
     */
    Integer formDataReportListByUserCount(String userId, String formName, String personResponsible,
                                          String formGroupId, String responsibleDepartment, String riskWarning);

    /**
     * 根据表单ID查询报表列表
     */
    List<FormDesign> formDataReportListByFormId(String userId, Integer formId);

    /**
     * 查询表单预警设置
     */
    List<FormDesignWarningVO> findWarningsByFormId(Integer formId);

    /**
     * 保存表单预警设置
     */
    boolean saveWarnings(Integer formId, List<FormDesignWarningVO> warnings);

    /**
     * 删除表单预警设置
     */
    boolean deleteWarningsByFormId(Integer formId);

    /**
     * 查询表单明细数据
     */
    List<Map<String, Object>> findFormDetailData(Integer formId, String tableName, String userId, String deptId,
                                                  String startTime, String endTime);

    /**
     * 查询表单字段数据（用于仪表盘）
     */
    Map<String, Object> findFormFieldData(Integer formId, String tableName, String fieldName,
                                           String userId, String deptId, String startTime, String endTime);

    /**
     * 查询仪表盘序列数据
     */
    List<Map<String, Object>> findDashboardData(Integer formId, String tableName, String fieldName,
                                                 String userId, String deptId, String periodType, int limit);

    /**
     * 查询关联指标数据
     */
    List<Map<String, Object>> findRelevanceData(Integer formId, String userId);

    /**
     * 查询关注表单
     */
    List<String> findFollowFormIds(String userId);

    /**
     * 检查用户是否关注表单
     */
    boolean isFollowWithInterest(String formId, String userId);

    /**
     * 关注/取消关注表单
     */
    boolean toggleFollow(String formId, String userId, boolean follow);

    // ==================== 新增缺失方法 ====================

    /**
     * 查询历史版本列表
     */
    List<FormDesign> findVersionHistory(Integer formId, Integer pageNo, Integer pageSize);

    /**
     * 统计历史版本数量
     */
    long countVersionHistory(Integer formId);

    /**
     * @param formId 表单ID
     * @param userId 发布人ID
     * @param userName 发布人名称
     * @return 是否发布成功
     */
    boolean publish(Integer formId, String userId, String userName);

    /**
     * @param formId 表单ID
     * @return 是否下线成功
     */
    boolean undeploy(Integer formId);

    /**
     * 分页查询表单
     */
    List<FormDesign> findFormPage(org.flowengine.application.form.dto.FormDesignQueryDTO query);

    /**
     * 统计分页总数
     */
    long countFormPage(org.flowengine.application.form.dto.FormDesignQueryDTO query);

    // 以下方法供报表与权限应用服务使用。加端口是为了让应用层不直接持有 Mapper/PO：
    // 报表类原先在 form-api 里直连 Mapper，归位到 application 模块后会产生反向依赖。

    /** 按表名模式查表单数据表（表名已由调用方白名单校验） */
    List<String> selectFormDataTables(String tableNamePattern);

    /** 查表中是否存在指定字段（字段名已由调用方白名单校验） */
    List<String> selectTableColumns(String tableName, String columnName);

    /** 表单明细数据参数化查询 */
    List<Map<String, Object>> selectFormDetailData(List<String> tables, String selectFields, String userId,
                                                    String deptId, String startTime, String endTime, String period);

    /** 组成分析参数化查询 */
    List<Map<String, Object>> selectFormCompositionData(List<String> tables, String field, String userId,
                                                         String deptId, String startTime, String endTime, String period,
                                                         List<String> specifyDataList);

}
