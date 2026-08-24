package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 知识栏目用户权限 PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("qs_knowledge_column_user")
public class KnowledgeColumnUserPO extends CommunityBasePO {

    /** 栏目ID */
    private String columnId;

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
