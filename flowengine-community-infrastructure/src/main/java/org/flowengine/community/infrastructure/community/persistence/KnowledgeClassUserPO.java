package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 知识分类用户权限 PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("qs_knowledge_class_user")
public class KnowledgeClassUserPO extends CommunityBasePO {

    /** 分类ID */
    private String classId;

    /** 用户ID */
    private String userId;

    /** 用户名称 */
    private String userName;

    /** 权限类型：1-查看 2-编辑 3-管理 */
    private Integer permissionType;

    /** 权限类型：1-查看 2-编辑 3-管理 */
    private Integer type;

    /** 备注 */
    private String remark;
}
