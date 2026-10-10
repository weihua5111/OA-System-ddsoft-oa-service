package org.flowengine.okr.domain.gateway;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 建任务入参（跨域写命令）。
 * 20261010-chenweihua：OKR「一键拆解」时向任务域提交的建任务请求。
 *
 * <p>只带 OKR 侧能确定的字段，任务域自己的默认值（编号生成、初始状态、租户等）
 * 由其自行补齐——OKR 侧填得越多，越容易在任务域改契约时编译不过。
 */
@Data
public class OkrTaskCreateCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 任务标题，一般取自 KR 标题 */
    private String title;

    private String description;

    /** 负责人 */
    private Long ownerId;

    /** 归属部门 */
    private Long deptId;

    private LocalDateTime planStart;

    private LocalDateTime planEnd;

    /** 关联项目 id（可空），用于任务侧与项目联动 */
    private Long projectId;
}
