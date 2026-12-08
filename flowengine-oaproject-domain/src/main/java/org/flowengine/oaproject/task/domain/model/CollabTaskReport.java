package org.flowengine.oaproject.task.domain.model;

import java.time.LocalDateTime;

/**
 * CollabTaskReport 持久化对象契约。
 *
 * <p>PO 实现本接口，使 application 只依赖领域抽象。
 * 字段与 PO 一一对应，避免转换层引入行为差异。
 *
 * <p>本接口无注解、无框架依赖；MyBatis-Plus 元数据仍由 infrastructure 侧 PO 上的注解提供。
 */
public interface CollabTaskReport {

    Long getId();

    void setId(Long value);

    Long getTaskId();

    void setTaskId(Long value);

    String getReportType();

    void setReportType(String value);

    String getContent();

    void setContent(String value);

    String getWorkDate();

    void setWorkDate(String value);

    Integer getReviewStatus();

    void setReviewStatus(Integer value);

    String getReviewComment();

    void setReviewComment(String value);

    Long getReviewerId();

    void setReviewerId(Long value);

    String getReviewerName();

    void setReviewerName(String value);

    LocalDateTime getReviewTime();

    void setReviewTime(LocalDateTime value);

    String getReportCategory();

    void setReportCategory(String value);

    String getWorkItems();

    void setWorkItems(String value);

    Integer getFinished();

    void setFinished(Integer value);

    Integer getFinishProgress();

    void setFinishProgress(Integer value);

    Integer getActualHours();

    void setActualHours(Integer value);

    String getProblems();

    void setProblems(String value);

    String getSolutions();

    void setSolutions(String value);

    String getSupports();

    void setSupports(String value);

    String getNextPlan();

    void setNextPlan(String value);

    Integer getReviewApproved();

    void setReviewApproved(Integer value);

    String getSubmitterName();

    void setSubmitterName(String value);

    Long getCreateBy();

    void setCreateBy(Long value);

    LocalDateTime getCreateTime();

    void setCreateTime(LocalDateTime value);

    Integer getDelFlag();

    void setDelFlag(Integer value);
}
