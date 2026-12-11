package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.translation.annotation.Translation;
import org.flowengine.common.translation.constant.TransConstant;
import org.flowengine.okr.domain.enums.ObjectiveStatusEnum;
import org.flowengine.okr.domain.enums.ObjectiveVisibilityEnum;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * OKR 目标 O。
 * 对齐树节点，靠 parent_id + level 双写。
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
     * 库里只存 owner_id，前端 12 处要显示姓名。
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
     * 需求 8「作者自己决定这条目标共享到哪一层」，取值见
     * {@link org.flowengine.okr.domain.enums.ObjectiveVisibilityEnum}；
     * 空/未知码 = 未声明，按既有 sys_dept 数据权限口径判定，不做任何放大与收窄。
     * public_wall 档同时决定 {@link #isPublic}（服务层按档位反推，不留两个真源）。
     */
    private String visibility;

    /**
     * 目标附件 JSON 数组：[{"ossId":"..","name":"文件名","url":"访问路径"}]。
     * 附件不可变、无按附件反查需求，用文本列存 JSON，不单独建附件表。
     */
    private String attachJson;

    /**
     * 参与人 JSON 数组：[{"id":"用户id","name":"姓名"}]。
     * 与附件同一形态的文本列。参与人可新建该目标下的 KR，
     * 写权限判定在服务层解析本字段，不额外建关联表。
     */
    private String participantJson;

    /**
     * 抄送人 JSON 数组：[{"id":"用户id","name":"姓名"}]。
     * 仅接收通知，不参与协作、不获得写权限。
     */
    private String ccJson;

    /**
     * 协作人用户 id 列表（<b>仅内存</b>，无对应表列）。
     * 入参从 ObjectiveCmd 带过来、出参由服务层按目标批量回填。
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

    // ==================== 领域规则 ====================
    // 这些不变量原先写在 ObjectiveApplicationService 里，实体只是数据袋。
    // 规则跟着数据走：任何入口（应用服务、批处理、将来的新端点）改这个实体，
    // 都必须过同一套校验，而不是各自复制一遍 if。

    /**
     * 身份完整性：标题与负责人缺一不可。
     *
     * <p>负责人是<b>唯一</b>负责人（NOT NULL）——多人共责等于无人负责。
     * 创建与更新共用此校验，避免两处各写一遍导致口径漂移。
     */
    public void requireIdentity() {
        if (StringUtils.isBlank(title)) {
            throw new ServiceException("目标标题不能为空");
        }
        if (ownerId == null) {
            throw new ServiceException("目标负责人不能为空");
        }
    }

    /** 已放弃的目标不可再修改。放弃是终态，不是可回退的中间态。 */
    public void requireMutable() {
        if (ObjectiveStatusEnum.ofCode(status) == ObjectiveStatusEnum.ABANDONED) {
            throw new ServiceException("目标已放弃，不能再修改");
        }
    }

    /**
     * 对齐到父目标：归一 parentId、校验同周期、推导层级。
     *
     * <p>parentId 为 null 归一为 0（顶层），避免库里 null 与 0 两种「顶层」表示并存。
     * <p>level 冗余落库供组织下钻免递归：顶层 1，子级 = 父级 + 1；
     * 父级 level 缺失时按 2 兜底（历史脏数据不应让新建失败）。
     * <p>跨周期对齐被拒绝：不同周期的目标没有可比性，对齐树会失去意义。
     *
     * @param parent 父目标实体；parentId 为 0 时传 null
     */
    public void alignToParent(FeOkrObjective parent) {
        long pid = parentId == null ? 0L : parentId;
        this.parentId = pid;
        if (pid == 0L) {
            this.level = 1;
            return;
        }
        if (parent == null) {
            throw new ServiceException("父目标不存在或已删除");
        }
        if (!parent.getCycleId().equals(cycleId)) {
            throw new ServiceException("父目标与当前目标不属于同一周期，不能建立对齐关系");
        }
        this.level = parent.getLevel() == null ? 2 : parent.getLevel() + 1;
    }

    /** 创建时的缺省值：状态进行中、未删除、进度 0。只补空值，不覆盖调用方显式传入的。 */
    public void initForCreate() {
        if (StringUtils.isBlank(status)) {
            this.status = ObjectiveStatusEnum.ACTIVE.getCode();
        }
        this.delFlag = "0";
        if (progress == null) {
            this.progress = 0;
        }
    }

    /**
     * 放弃目标：原因必填，状态与原因一起落。
     *
     * <p>原因必填是产品要求——放弃是要被复盘的决策，无原因的放弃等于丢失信息。
     * 状态与原因在同一方法里写，避免出现「已放弃但没原因」的中间态。
     */
    public void abandonWith(String reason) {
        if (StringUtils.isBlank(reason)) {
            throw new ServiceException("放弃目标必须填写原因");
        }
        this.status = ObjectiveStatusEnum.ABANDONED.getCode();
        this.abandonReason = reason;
    }

    /**
     * 是否作者本人（负责人或创建人）。
     *
     * <p>作者身份是实体自己的属性，不该由每个调用方各写一遍
     * {@code userId.equals(ownerId) || userId.equals(createBy)}——
     * 漏一个条件就是越权，多一个条件就是误拒。
     *
     * @param userId 待判定用户；null 一律不是作者
     */
    public boolean isAuthor(Long userId) {
        return userId != null && (userId.equals(ownerId) || userId.equals(createBy));
    }

    /** 是否挂在公开墙上。is_public 是历史列，由档位反推，读取时只认 '1'。 */
    public boolean isPublicWall() {
        return "1".equals(isPublic);
    }

    /**
     * 落可见性档位，并同步 is_public。
     *
     * <p><b>is_public 由档位反推，不留两个真源</b>：
     * 公开墙列表按 is_public 取数、详情页按档位显示文案，
     * 两者各写各的就会出现「档位是 company、is_public 却是 1」，
     * 同一条目标在两处说法不一。所以写入必须经此方法，不允许分别 set。
     */
    public void applyVisibility(ObjectiveVisibilityEnum visibility) {
        this.visibility = visibility.getCode();
        this.isPublic = visibility.isPublicWall() ? "1" : "0";
    }
}
