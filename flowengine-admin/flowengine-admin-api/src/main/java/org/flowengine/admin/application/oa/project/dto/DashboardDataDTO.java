package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 首页仪表盘数据DTO
 * 对应前端 DashboardData 接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class DashboardDataDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Integer userCount;
    private Integer onlineCount;
    private Integer taskCount;
    private Integer noticeCount;
    private String userName;
    private String userAvatar;
    private String department;
    private String position;
    private List<ProjectNewsDTO> projectNews;

    @Data
    public static class ProjectNewsDTO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String id;
        private String title;
        private String content;
        private String time;
        private String type;
    }
}
