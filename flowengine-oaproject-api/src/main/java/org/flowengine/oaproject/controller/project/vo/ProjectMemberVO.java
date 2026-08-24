package org.flowengine.oaproject.controller.project.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectMemberVO {

    private Long id;

    private Long projectId;

    private Long userId;

    private String userName;

    private String role;

    private LocalDateTime joinTime;
}
