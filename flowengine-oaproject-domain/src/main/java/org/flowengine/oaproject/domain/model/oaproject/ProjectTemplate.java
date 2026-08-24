package org.flowengine.oaproject.domain.model.oaproject;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;

/**
 * 项目模板聚合根
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ProjectTemplate extends AggregateRoot<ProjectTemplate> {

    /** 模板名称 */
    @NotBlank(message = "模板名称不能为空")
    private String templateName;

    /** 模板编码 */
    @NotBlank(message = "模板编码不能为空")
    private String templateCode;

    /** 模板类型：1-敏捷 2-瀑布 */
    private Integer templateType;

    /** 默认阶段数 */
    private Integer defaultStageCount;

    /** 模板描述 */
    private String description;

    /** 可见性：1-私有 2-团队 3-公开 */
    private Integer visibility;

    /** 创建者用户ID */
    private Long creatorUserId;

    @Override
    protected Class<ProjectTemplate> getType() {
        return ProjectTemplate.class;
    }

    @Override
    public void applyEvent(DomainEvent event) {
        // 当前领域模型未启用事件回放，留空即可
    }
}
