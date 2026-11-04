package org.flowengine.admin.application.business.dto;

import lombok.Data;

import java.util.List;

/**
 * 问题管理-栏目/分类保存入参
 * <p>
 * 20261104-chenweihua：新增。saveColumn 与 saveClass 共用本结构，
 * 分类保存时 columnId 有值、栏目保存时 columnId 为 null。
 * users 为 null 表示不改动已有人权限；为空列表表示清空。
 *
 * @author ChenWeihua
 */
@Data
public class QuestionKnowledgeSaveDTO {

    /** 主键：null=新增，非 null=更新 */
    private Long id;

    /** 所属栏目ID（仅分类使用，允许为空） */
    private Long columnId;

    /** 所属模块ID（栏目必填；分类允许空串） */
    private String moduleId;

    /** 名称 */
    private String name;

    /** 排序号 */
    private Integer sort;

    /** 管理权限，逗号分隔 */
    private String managerAuth;

    /** 人权限列表，整体覆盖 */
    private List<UserItem> users;

    /**
     * 人权限条目
     * 20261104-chenweihua：新增
     */
    @Data
    public static class UserItem {

        /** 用户ID */
        private String userId;

        /** 用户名称 */
        private String userName;

        /** 权限类型：1可发布 2可查看 3管理人员 4审批人员 */
        private Integer type;
    }
}
