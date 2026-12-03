package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 文件过滤规则（domain 模型）。
 *
 * <p>字段与 infrastructure 的 {@code FeFileFilteringRulePO} 中业务使用部分一一对应；
 * 规则体以 JSON 字符串保存，解析逻辑仍留在 application 层。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileFilteringRule {

    private Long id;

    /** 关联文件ID，为空表示全局规则 */
    private Long fileId;

    private String ruleName;

    /** 1=白名单 2=黑名单 */
    private String ruleType;

    /** 权限对象ID（用户/角色/部门） */
    private String supportObjId;

    /** 权限对象类型：1=用户 2=角色 3=部门 */
    private String supportObjType;

    /** JSON 格式规则 */
    private String filteringRule;

    private Integer priority;

    /** 0=禁用 1=启用 */
    private String enabled;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String delFlag;
}
