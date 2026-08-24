package org.flowengine.domain.model.form.repository;

import org.flowengine.domain.model.form.aggregate.FormDesign;
import org.flowengine.domain.model.form.aggregate.FormDesignGroup;
import org.flowengine.domain.model.form.vo.FormDesignWarningVO;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 20260328-陈伟华-表单设计仓储接口
 */
public interface FormDesignRepository {

    // ==================== 基础 CRUD ====================

    Optional<FormDesign> findById(Integer formId);

    FormDesign save(FormDesign formDesign);

    boolean deleteByIds(Integer[] formIds);

    /**
     * 20260328-陈伟华-物理删除单条表单（内部用于批量删除等）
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
     * 20260605-陈伟华-获取表单内容JSON字符串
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
     * 20260328-陈伟华-查询表单数据报表列表（全部）
     */
    List<FormDesign> formDataReportListAll(String formName, String personResponsible, String formGroupId,
                                           String responsibleDepartment, String riskWarning, int pageNo, int pageSize);

    /**
     * 20260328-陈伟华-查询表单数据报表列表（关注）
     */
    List<FormDesign> formDataReportListByUser(String userId, String formName, String personResponsible,
                                              String formGroupId, String responsibleDepartment, String riskWarning,
                                              int pageNo, int pageSize);

    /**
     * 20260328-陈伟华-查询表单数据报表总数（全部）
     */
    Integer formDataReportListAllCount(String formName, String personResponsible, String formGroupId,
                                       String responsibleDepartment, String riskWarning);

    /**
     * 20260328-陈伟华-查询表单数据报表总数（关注）
     */
    Integer formDataReportListByUserCount(String userId, String formName, String personResponsible,
                                          String formGroupId, String responsibleDepartment, String riskWarning);

    /**
     * 20260328-陈伟华-根据表单ID查询报表列表
     */
    List<FormDesign> formDataReportListByFormId(String userId, Integer formId);

    /**
     * 20260328-陈伟华-查询表单预警设置
     */
    List<FormDesignWarningVO> findWarningsByFormId(Integer formId);

    /**
     * 20260328-陈伟华-保存表单预警设置
     */
    boolean saveWarnings(Integer formId, List<FormDesignWarningVO> warnings);

    /**
     * 20260328-陈伟华-删除表单预警设置
     */
    boolean deleteWarningsByFormId(Integer formId);

    /**
     * 20260328-陈伟华-查询表单明细数据
     */
    List<Map<String, Object>> findFormDetailData(Integer formId, String tableName, String userId, String deptId,
                                                  String startTime, String endTime);

    /**
     * 20260328-陈伟华-查询表单字段数据（用于仪表盘）
     */
    Map<String, Object> findFormFieldData(Integer formId, String tableName, String fieldName,
                                           String userId, String deptId, String startTime, String endTime);

    /**
     * 20260328-陈伟华-查询仪表盘序列数据
     */
    List<Map<String, Object>> findDashboardData(Integer formId, String tableName, String fieldName,
                                                 String userId, String deptId, String periodType, int limit);

    /**
     * 20260328-陈伟华-查询关联指标数据
     */
    List<Map<String, Object>> findRelevanceData(Integer formId, String userId);

    /**
     * 20260328-陈伟华-查询关注表单
     */
    List<String> findFollowFormIds(String userId);

    /**
     * 20260328-陈伟华-检查用户是否关注表单
     */
    boolean isFollowWithInterest(String formId, String userId);

    /**
     * 20260328-陈伟华-关注/取消关注表单
     */
    boolean toggleFollow(String formId, String userId, boolean follow);

    // ==================== 新增缺失方法 ====================

    /**
     * 20260328-陈伟华-查询历史版本列表
     */
    List<FormDesign> findVersionHistory(Integer formId, Integer pageNo, Integer pageSize);

    /**
     * 20260328-陈伟华-统计历史版本数量
     */
    long countVersionHistory(Integer formId);

    /**
     * 20260405-发布表单
     * @param formId 表单ID
     * @param userId 发布人ID
     * @param userName 发布人名称
     * @return 是否发布成功
     */
    boolean publish(Integer formId, String userId, String userName);

    /**
     * 20260405-下线表单
     * @param formId 表单ID
     * @return 是否下线成功
     */
    boolean undeploy(Integer formId);

    /**
     * 20260328-陈伟华-分页查询表单
     */
    List<FormDesign> findFormPage(org.flowengine.application.form.dto.FormDesignQueryDTO query);

    /**
     * 20260328-陈伟华-统计分页总数
     */
    long countFormPage(org.flowengine.application.form.dto.FormDesignQueryDTO query);
}
