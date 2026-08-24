package org.flowengine.community.application.oa.dto;

import java.time.LocalDateTime;

/**
 * 项目成员VO - 用于成员列表展示
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record ProjectMemberVO(
    String id,
    String projectId,
    String stageId,
    String userId,
    String userName,
    String userPhoto,
    String type,
    Integer sort,
    String createTime
) {
    /**
     * 成员类型枚举
     */
    public enum MemberType {
        PROJECT_MANAGER("1", "项目经理"),
        RESPONSIBLE("2", "责任人"),
        MEMBER("3", "项目成员"),
        READONLY("4", "只读人员"),
        MONITOR("5", "监控人员"),
        STAGE_MANAGER("6", "阶段负责人"),
        STAGE_MEMBER("7", "阶段成员"),
        STAGE_READONLY("8", "阶段只读"),
        STAGE_MONITOR("9", "阶段监控");

        private final String code;
        private final String label;

        MemberType(String code, String label) {
            this.code = code;
            this.label = label;
        }

        public String getCode() {
            return code;
        }

        public String getLabel() {
            return label;
        }

        public static MemberType fromCode(String code) {
            for (MemberType t : values()) {
                if (t.code.equals(code)) return t;
            }
            return MEMBER;
        }
    }

    /**
     * 创建成员VO
     */
    public static ProjectMemberVO of(String id, String projectId, String userId, String userName, 
                                     String userPhoto, String type, Integer sort) {
        return new ProjectMemberVO(id, projectId, null, userId, userName, userPhoto, type, sort, null);
    }
}
