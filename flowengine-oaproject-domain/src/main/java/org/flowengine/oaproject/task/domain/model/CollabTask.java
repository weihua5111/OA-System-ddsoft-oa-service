package org.flowengine.oaproject.task.domain.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * CollabTask 持久化对象契约。
 *
 * <p>PO 实现本接口，使 application 只依赖领域抽象。
 * 字段与 PO 一一对应，避免转换层引入行为差异。
 *
 * <p>本接口无注解、无框架依赖；MyBatis-Plus 元数据仍由 infrastructure 侧 PO 上的注解提供。
 */
public interface CollabTask {

    Long getId();

    void setId(Long value);

    String getTaskNo();

    void setTaskNo(String value);

    String getTitle();

    void setTitle(String value);

    String getDescription();

    void setDescription(String value);

    String getType();

    void setType(String value);

    String getCategory();

    void setCategory(String value);

    Integer getStatus();

    void setStatus(Integer value);

    Integer getPriority();

    void setPriority(Integer value);

    Long getParentId();

    void setParentId(Long value);

    Long getRootId();

    void setRootId(Long value);

    Integer getLevel();

    void setLevel(Integer value);

    Long getOwnerId();

    void setOwnerId(Long value);

    Long getCreatorId();

    void setCreatorId(Long value);

    String getParticipantIds();

    void setParticipantIds(String value);

    String getCcIds();

    void setCcIds(String value);

    String getMonitorIds();

    void setMonitorIds(String value);

    String getAssigneeType();

    void setAssigneeType(String value);

    Long getDeptId();

    void setDeptId(Long value);

    Long getProjectId();

    void setProjectId(Long value);

    String getProjectIds();

    void setProjectIds(String value);

    String getGoalIds();

    void setGoalIds(String value);

    Long getModuleId();

    void setModuleId(Long value);

    LocalDateTime getPlanStart();

    void setPlanStart(LocalDateTime value);

    LocalDateTime getPlanEnd();

    void setPlanEnd(LocalDateTime value);

    LocalDateTime getActualStart();

    void setActualStart(LocalDateTime value);

    LocalDateTime getActualEnd();

    void setActualEnd(LocalDateTime value);

    LocalDateTime getDueDate();

    void setDueDate(LocalDateTime value);

    LocalDateTime getCompleteTime();

    void setCompleteTime(LocalDateTime value);

    Integer getEstHours();

    void setEstHours(Integer value);

    Integer getActualHours();

    void setActualHours(Integer value);

    BigDecimal getStoryPoints();

    void setStoryPoints(BigDecimal value);

    Integer getWeight();

    void setWeight(Integer value);

    Integer getProgress();

    void setProgress(Integer value);

    Integer getRiskLevel();

    void setRiskLevel(Integer value);

    String getAcceptanceCriteria();

    void setAcceptanceCriteria(String value);

    String getTags();

    void setTags(String value);

    String getCustomFields();

    void setCustomFields(String value);

    Long getSetId();

    void setSetId(Long value);

    String getSource();

    void setSource(String value);

    Long getSourceId();

    void setSourceId(Long value);

    String getBizType();

    void setBizType(String value);

    Long getBizId();

    void setBizId(Long value);

    String getBizName();

    void setBizName(String value);

    String getSourceStatus();

    void setSourceStatus(String value);

    String getSourceUrl();

    void setSourceUrl(String value);

    String getWatchers();

    void setWatchers(String value);

    Integer getReadFlag();

    void setReadFlag(Integer value);

    Integer getSortOrder();

    void setSortOrder(Integer value);

    Integer getVersion();

    void setVersion(Integer value);

    Long getCreateBy();

    void setCreateBy(Long value);

    LocalDateTime getCreateTime();

    void setCreateTime(LocalDateTime value);

    Long getUpdateBy();

    void setUpdateBy(Long value);

    LocalDateTime getUpdateTime();

    void setUpdateTime(LocalDateTime value);

    Integer getDelFlag();

    void setDelFlag(Integer value);

    Long getDeleteBy();

    void setDeleteBy(Long value);

    LocalDateTime getDeleteTime();

    void setDeleteTime(LocalDateTime value);
}
