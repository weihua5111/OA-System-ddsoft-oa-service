package org.flowengine.application.oa.task.dto;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * 任务指派DTO
 */
public class TaskAssignDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 备注 */
    private String memo;

    /** 团队成员列表 */
    private List<TaskWorkerDTO> oaTaskTeamWorkerList;

    public TaskAssignDTO() {}

    public String getMemo() { return memo; }
    public void setMemo(String memo) { this.memo = memo; }

    public List<TaskWorkerDTO> getOaTaskTeamWorkerList() { return oaTaskTeamWorkerList; }
    public void setOaTaskTeamWorkerList(List<TaskWorkerDTO> oaTaskTeamWorkerList) { this.oaTaskTeamWorkerList = oaTaskTeamWorkerList; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TaskAssignDTO that = (TaskAssignDTO) o;
        return Objects.equals(memo, that.memo);
    }

    @Override
    public int hashCode() {
        return Objects.hash(memo);
    }

    @Override
    public String toString() {
        return "TaskAssignDTO{" +
                "memo='" + memo + '\'' +
                '}';
    }

    /**
     * 任务成员关系DTO
     */
    public static class TaskWorkerDTO implements Serializable {
        private static final long serialVersionUID = 1L;

        /** 类型(1-执行人 2-负责人 3-抄送人) */
        private Integer type;

        /** 成员信息 */
        private TaskMemberDTO teamWorker;

        public TaskWorkerDTO() {}

        public Integer getType() { return type; }
        public void setType(Integer type) { this.type = type; }

        public TaskMemberDTO getTeamWorker() { return teamWorker; }
        public void setTeamWorker(TaskMemberDTO teamWorker) { this.teamWorker = teamWorker; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            TaskWorkerDTO that = (TaskWorkerDTO) o;
            return Objects.equals(type, that.type) && Objects.equals(teamWorker, that.teamWorker);
        }

        @Override
        public int hashCode() {
            return Objects.hash(type, teamWorker);
        }

        @Override
        public String toString() {
            return "TaskWorkerDTO{type=" + type + '}';
        }
    }

    /**
     * 任务成员DTO
     */
    public static class TaskMemberDTO implements Serializable {
        private static final long serialVersionUID = 1L;

        private String id;
        private String name;
        private String photo;

        public TaskMemberDTO() {}

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }

        public String getPhoto() { return photo; }
        public void setPhoto(String photo) { this.photo = photo; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            TaskMemberDTO that = (TaskMemberDTO) o;
            return Objects.equals(id, that.id);
        }

        @Override
        public int hashCode() {
            return Objects.hash(id);
        }

        @Override
        public String toString() {
            return "TaskMemberDTO{id='" + id + "', name='" + name + "'}";
        }
    }
}
