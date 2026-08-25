package org.flowengine.application.topology.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 20260417-拓扑图保存请求DTO
 */
@Data
public class TopologySaveDTO {

    /** 主键ID（更新时传入） */
    private Long id;

    /** 拓扑图名称 */
    @NotBlank(message = "拓扑图名称不能为空")
    @Size(max = 100, message = "拓扑图名称长度不能超过100")
    private String topologyName;

    /** 拓扑图存储路径/URL */
    private String topologyUrl;

    /** 拓扑图类型 */
    private String type;

    /** 描述 */
    @Size(max = 500, message = "描述长度不能超过500")
    private String description;

    /** 封面图路径 */
    private String cover;

    /** 状态 */
    private String status;

    /** 备注 */
    private String remark;

    /** 成员信息列表 */
    private java.util.List<MemberDTO> memberList;
}
