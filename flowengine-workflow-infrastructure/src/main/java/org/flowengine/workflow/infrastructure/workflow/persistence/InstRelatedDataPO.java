package org.flowengine.workflow.infrastructure.workflow.persistence;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程实例相关数据实体
 * 兼容oa-jees…系统: com.huarui.flowsvc.model.InstRelatedData
 */
@Data
public class InstRelatedDataPO {

    private String id;
    private String instId;          // 流程实例ID
    private String stepId;          // 流程步骤ID
    private String dateId;          // 选择器数据ID
    private String loginName;        // 登录账号
    private String userName;        // 用户名称
    private String moduleName;      // 模块名称
    private String dataContent;     // 数据内容
    private LocalDateTime createTime; // 创建时间
    private Integer sortNo;         // 排序号
    private Boolean isDelete;       // 是否可删除

    public InstRelatedDataPO() {
    }

    public InstRelatedDataPO(String instId, String stepId, String loginName, String userName) {
        this.instId = instId;
        this.stepId = stepId;
        this.loginName = loginName;
        this.userName = userName;
        this.createTime = LocalDateTime.now();
    }
}
