package org.flowengine.answer.application.dto;

import lombok.Data;

/**
 * 分类管理入参命令（新增/编辑共用，Task 10）。
 * 20261126-chenweihua：只承载允许编辑的字段（name/sort/status），
 * 与 CategoryRepository.update 的列口径一致——tenantId/delFlag/审计字段不经请求体改动。
 * 校验（name 非空≤50、重名抛、status 白名单）在 AnswerAdminApplicationService 手写 if + ServiceException。
 */
@Data
public class CategoryCmd {

    /** 分类名称（非空，≤50 字，未删除范围内唯一） */
    private String name;

    /** 展示排序，小值在前（新增缺省 0；编辑 null 表示不动） */
    private Integer sort;

    /** char(1)：0 启用 / 1 停用（新增缺省 0；编辑 null 表示不动） */
    private String status;
}
