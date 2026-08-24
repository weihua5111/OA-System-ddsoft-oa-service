package org.flowengine.application.oa.docsum.dto;

import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

/**
 * 日工作纪实创建DTO
 *
 * @author 陈伟华
 */
public class DocSumDayCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键ID(更新时使用) */
    private String id;

    /** 工作日期 */
    @NotNull(message = "工作日期不能为空")
    private LocalDate workDate;

    /** 今日完成工作 */
    private String completedWork;

    /** 明日工作计划 */
    private String tomorrowPlan;

    /** 今日问题/心得 */
    private String problems;

    /** 备注 */
    private String remarks;

    /** 是否提交(0-草稿 1-已提交) */
    private Integer status = 0;

    public DocSumDayCreateDTO() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public LocalDate getWorkDate() {
        return workDate;
    }

    public void setWorkDate(LocalDate workDate) {
        this.workDate = workDate;
    }

    public String getCompletedWork() {
        return completedWork;
    }

    public void setCompletedWork(String completedWork) {
        this.completedWork = completedWork;
    }

    public String getTomorrowPlan() {
        return tomorrowPlan;
    }

    public void setTomorrowPlan(String tomorrowPlan) {
        this.tomorrowPlan = tomorrowPlan;
    }

    public String getProblems() {
        return problems;
    }

    public void setProblems(String problems) {
        this.problems = problems;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DocSumDayCreateDTO that = (DocSumDayCreateDTO) o;
        return Objects.equals(id, that.id) &&
                Objects.equals(workDate, that.workDate) &&
                Objects.equals(completedWork, that.completedWork) &&
                Objects.equals(tomorrowPlan, that.tomorrowPlan) &&
                Objects.equals(problems, that.problems) &&
                Objects.equals(remarks, that.remarks) &&
                Objects.equals(status, that.status);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, workDate, completedWork, tomorrowPlan, problems, remarks, status);
    }

    @Override
    public String toString() {
        return "DocSumDayCreateDTO{" +
                "id='" + id + '\'' +
                ", workDate=" + workDate +
                ", completedWork='" + completedWork + '\'' +
                ", tomorrowPlan='" + tomorrowPlan + '\'' +
                ", problems='" + problems + '\'' +
                ", remarks='" + remarks + '\'' +
                ", status=" + status +
                '}';
    }
}
