package org.flowengine.community.application.oa.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 项目VO - 用于项目列表展示
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record ProjectVO(
    String id,
    String projectNo,
    String name,
    String title,
    String type,
    String status,
    LocalDateTime beginDate,
    LocalDateTime endDate,
    String label,
    String cover,
    Integer progress,
    String color,
    String emergency,
    String leaderId,
    String leaderName,
    String leaderPhoto,
    Integer memberCount,
    Integer taskCount,
    String createTime
) {
    /**
     * 项目状态枚举
     */
    public enum Status {
        PLANNING("planning", "规划中"),
        IN_PROGRESS("inProgress", "进行中"),
        COMPLETED("completed", "已完成"),
        SUSPENDED("suspended", "已挂起");

        private final String code;
        private final String label;

        Status(String code, String label) {
            this.code = code;
            this.label = label;
        }

        public String getCode() {
            return code;
        }

        public String getLabel() {
            return label;
        }

        public static Status fromCode(String code) {
            for (Status s : values()) {
                if (s.code.equals(code)) return s;
            }
            return PLANNING;
        }
    }

    /**
     * 紧急程度枚举
     */
    public enum Emergency {
        NORMAL("normal", "普通", "#595959"),
        URGENT("urgent", "紧急", "#faad14"),
        CRITICAL("critical", "非常紧急", "#f5222d");

        private final String code;
        private final String label;
        private final String color;

        Emergency(String code, String label, String color) {
            this.code = code;
            this.label = label;
            this.color = color;
        }

        public String getCode() {
            return code;
        }

        public String getLabel() {
            return label;
        }

        public String getColor() {
            return color;
        }
    }
}
