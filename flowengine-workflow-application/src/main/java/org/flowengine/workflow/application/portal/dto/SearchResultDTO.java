package org.flowengine.workflow.application.portal.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 全局搜索结果数据传输对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SearchResultDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String keyword;
    private String searchType;
    private long totalCount;
    private List<WorkflowSearchItem> workflows;
    private List<DocumentSearchItem> documents;
    private List<TaskSearchItem> tasks;
    private List<MeetingSearchItem> meetings;
    private List<ProjectSearchItem> projects;
    private List<FileSearchItem> files;
    private List<UserSearchItem> users;
    private List<FormSearchItem> forms;
    private List<NoteSearchItem> notes;
    private List<ContractSearchItem> contracts;
    private List<NoticeSearchItem> notices;
    private List<CommunitySearchItem> communities;
    private List<OtherSearchItem> others;
    private Long costTime;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WorkflowSearchItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String procId;
        private String procName;
        private String procKey;
        private String procCategory;
        private String status;
        private String createTime;
        private String updateTime;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DocumentSearchItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long id;
        private String title;
        private String content;
        private String docType;
        private String createBy;
        private String createTime;
        private Integer viewCount;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TaskSearchItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long id;
        private String taskNo;
        private String title;
        private String description;
        private String taskType;
        private String status;
        private String priority;
        private String creator;
        private String createTime;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MeetingSearchItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long id;
        private String meetingNo;
        private String meetingTitle;
        private String content;
        private String meetingType;
        private String hostName;
        private String status;
        private String startTime;
        private String createTime;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProjectSearchItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long id;
        private String projectNo;
        private String projectName;
        private String description;
        private String projectType;
        private String status;
        private String managerId;
        private Integer progress;
        private String createTime;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FileSearchItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long id;
        private String fileName;
        private String filePath;
        private String fileType;
        private String fileSuffix;
        private Long fileSize;
        private String description;
        private String createBy;
        private String createTime;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserSearchItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long userId;
        private String userName;
        private String nickName;
        private String email;
        private String phonenumber;
        private String deptId;
        private String status;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FormSearchItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long id;
        private String formId;
        private String formName;
        private String description;
        private String category;
        private String marketStatus;
        private String createBy;
        private String createTime;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class NoteSearchItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long id;
        private String title;
        private String content;
        private String summary;
        private String category;
        private String createBy;
        private String createTime;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ContractSearchItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long id;
        private String contractNo;
        private String contractName;
        private String contractType;
        private String partyA;
        private String partyB;
        private String status;
        private String createTime;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class NoticeSearchItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long id;
        private String title;
        private String content;
        private String noticeType;
        private String status;
        private String createBy;
        private String createTime;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CommunitySearchItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long id;
        private String title;
        private String content;
        private String module;
        private String userName;
        private Integer viewCount;
        private String createTime;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OtherSearchItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String module;
        private String title;
        private String summary;
        private String url;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String keyword;
        private String searchType;
        private long totalCount;
        private List<WorkflowSearchItem> workflows;
        private List<DocumentSearchItem> documents;
        private List<TaskSearchItem> tasks;
        private List<MeetingSearchItem> meetings;
        private List<ProjectSearchItem> projects;
        private List<FileSearchItem> files;
        private List<UserSearchItem> users;
        private List<FormSearchItem> forms;
        private List<NoteSearchItem> notes;
        private List<ContractSearchItem> contracts;
        private List<NoticeSearchItem> notices;
        private List<CommunitySearchItem> communities;
        private List<OtherSearchItem> others;
        private Long costTime;

        public Builder keyword(String keyword) { this.keyword = keyword; return this; }
        public Builder searchType(String searchType) { this.searchType = searchType; return this; }
        public Builder totalCount(long totalCount) { this.totalCount = totalCount; return this; }
        public Builder workflows(List<WorkflowSearchItem> workflows) { this.workflows = workflows; return this; }
        public Builder documents(List<DocumentSearchItem> documents) { this.documents = documents; return this; }
        public Builder tasks(List<TaskSearchItem> tasks) { this.tasks = tasks; return this; }
        public Builder meetings(List<MeetingSearchItem> meetings) { this.meetings = meetings; return this; }
        public Builder projects(List<ProjectSearchItem> projects) { this.projects = projects; return this; }
        public Builder files(List<FileSearchItem> files) { this.files = files; return this; }
        public Builder users(List<UserSearchItem> users) { this.users = users; return this; }
        public Builder forms(List<FormSearchItem> forms) { this.forms = forms; return this; }
        public Builder notes(List<NoteSearchItem> notes) { this.notes = notes; return this; }
        public Builder contracts(List<ContractSearchItem> contracts) { this.contracts = contracts; return this; }
        public Builder notices(List<NoticeSearchItem> notices) { this.notices = notices; return this; }
        public Builder communities(List<CommunitySearchItem> communities) { this.communities = communities; return this; }
        public Builder others(List<OtherSearchItem> others) { this.others = others; return this; }
        public Builder costTime(Long costTime) { this.costTime = costTime; return this; }

        public SearchResultDTO build() {
            return new SearchResultDTO(keyword, searchType, totalCount,
                workflows, documents, tasks, meetings, projects, files, users,
                forms, notes, contracts, notices, communities, others, costTime);
        }
    }
}
