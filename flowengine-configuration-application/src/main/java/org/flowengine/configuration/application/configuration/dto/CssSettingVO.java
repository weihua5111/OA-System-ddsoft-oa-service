package org.flowengine.configuration.application.configuration.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 20260823-陈伟华-自定义皮肤配置 VO
 * useMemberList / departmentList 为对象数组，键结构对齐 style-setting.vue：
 * 用户: { userId, userName, photo }；部门: { departmentId, departmentName }
 */
@Data
@Schema(description = "自定义皮肤配置")
public class CssSettingVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "皮肤ID")
    private Long id;

    @Schema(description = "皮肤名称")
    private String name;

    @Schema(description = "生效用户列表")
    private List<Map<String, Object>> useMemberList;

    @Schema(description = "生效部门列表")
    private List<Map<String, Object>> departmentList;
}