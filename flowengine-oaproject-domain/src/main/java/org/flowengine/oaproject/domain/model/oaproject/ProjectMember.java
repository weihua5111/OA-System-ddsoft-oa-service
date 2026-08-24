package org.flowengine.oaproject.domain.model.oaproject;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.flowengine.domain.ValueObject;

import java.time.LocalDateTime;

/**
 * 项目成员（值对象）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class ProjectMember extends ValueObject<ProjectMember> {

    /** 用户ID */
    private Long userId;

    /** 成员角色：1-负责人 2-开发者 3-测试 4-观察者 */
    private Integer role;

    /** 加入时间 */
    private LocalDateTime joinedAt;

    /** 是否已接受邀请 */
    private Boolean accepted;

    public boolean isOwner() {
        return role != null && role == 1;
    }

    public boolean isDeveloper() {
        return role != null && role == 2;
    }

    @Override
    public Object getValue() {
        return userId;
    }

    @Override
    protected Object[] getValueComponents() {
        return new Object[]{userId, role, joinedAt, accepted};
    }

    @Override
    protected Class<ProjectMember> getType() {
        return ProjectMember.class;
    }
}
