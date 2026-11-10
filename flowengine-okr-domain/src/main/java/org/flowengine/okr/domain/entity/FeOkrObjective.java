package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import org.flowengine.common.translation.annotation.Translation;
import org.flowengine.common.translation.constant.TransConstant;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * OKR 目标 O。
 * 20261010-chenweihua：对齐树节点，靠 parent_id + level 双写。
 *
 * <p>level 是冗余字段，为的是「取出某层全部目标」不用递归 CTE——组织下钻是统计页
 * 最高频查询，递归在跨部门大周期上代价不可接受。冗余的代价是移动节点时必须同步改
 * 整棵子树的 level，这由应用层在移动目标时统一处理。
 *
 * <p>project_id / project_no 是真实关联（v3.1 由「预留空字段」改定），
 * 一对多关系写在 O 上而非独立关联表：项目关系低频单向，独立表是过度设计。
 * <b>project_id 用 Long（bigint）</b>对齐 fe_oa_project.id 实际类型，不跟随 B 套 PO 的 String 声明。
 */
@Data
@Accessors(chain = true)
public class FeOkrObjective implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long cycleId;

    /** 父目标，0 表示顶层 */
    private Long parentId;

    private String objectiveNo;

    private String title;

    private String description;

    /** 层级深度，1 起 */
    private Integer level;

    /** 唯一负责人，NOT NULL */
    private Long ownerId;

    /**
     * 负责人姓名（展示字段，<b>无对应表列</b>）。
     * 20261106-chenweihua：库里只存 owner_id，前端 12 处要显示姓名。
     * 走 @Translation 而不是在 SQL 里 join sys_user：翻译实现按 id 命中 Redis 用户缓存，
     * 列表一页 50 条也只查缓存，不产生 N+1（规范 §3.1）；join 则要把 sys_user 拖进 OKR 的表边界。
     */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "ownerId")
    private String ownerName;

    private Long deptId;

    /** 同级权重 0-100 */
    private BigDecimal weight;

    private Integer progress;

    /** draft / active / completed / abandoned */
    private String status;

    /** committed 承诺型 / aspirational 挑战型 */
    private String objectiveType;

    /** 关联项目 id，bigint 对齐 fe_oa_project.id */
    private Long projectId;

    private String projectNo;

    /** 1 公开墙可见 */
    private String isPublic;

    /**
     * 可见性档位（private / specified / dept / dept_sub / company / public_wall）。
     * 20261110-chenweihua：需求 8「作者自己决定这条目标共享到哪一层」，取值见
     * {@link org.flowengine.okr.domain.enums.ObjectiveVisibilityEnum}；
     * 空/未知码 = 未声明，按既有 sys_dept 数据权限口径判定，不做任何放大与收窄。
     * public_wall 档同时决定 {@link #isPublic}（服务层按档位反推，不留两个真源）。
     */
    private String visibility;

    /**
     * 目标附件 JSON 数组：[{"ossId":"..","name":"文件名","url":"访问路径"}]。
     * 20261107-chenweihua：附件不可变、无按附件反查需求，用文本列存 JSON，不单独建附件表。
     */
    private String attachJson;

    /**
     * 参与人 JSON 数组：[{"id":"用户id","name":"姓名"}]。
     * 20261107-chenweihua：与附件同一形态的文本列。参与人可新建该目标下的 KR，
     * 写权限判定在服务层解析本字段，不额外建关联表。
     */
    private String participantJson;

    /**
     * 抄送人 JSON 数组：[{"id":"用户id","name":"姓名"}]。
     * 20261107-chenweihua：仅接收通知，不参与协作、不获得写权限。
     */
    private String ccJson;

    /**
     * 协作人用户 id 列表（<b>仅内存</b>，无对应表列）。
     * 20261107-chenweihua：入参从 ObjectiveCmd 带过来、出参由服务层按目标批量回填。
     * 真实关联落在 fe_okr_objective_collaborator，本字段只用于一次请求内传递，不映射数据库列。
     */
    private transient List<Long> collaboratorIds;

    /** 放弃原因，状态置 abandoned 时必填 */
    private String abandonReason;

    private Integer sortOrder;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
