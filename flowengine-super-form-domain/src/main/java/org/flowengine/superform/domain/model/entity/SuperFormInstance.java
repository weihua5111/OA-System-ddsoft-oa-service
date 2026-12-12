package org.flowengine.superform.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.superform.domain.rule.SuperFormIdRules;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 超级表单实例实体
 * <p>
 * 一条记录 = 按某个配置实际造出来的一份超级表单。它是实例的聚合根：
 * 主表表单数据本身不存这里（复用 formDesign 的 fe_frm_* 物理表，本实体只持有其 biz_key），
 * 各业务 tab 的记录也不存这里（存 super_form_instance_record，由本实体聚合）。
 * <p>
 * 超级表格 tab 的行数据落在专属物理表 fe_sf_tbl_&lt;configId&gt;，
 * 不写入任何现有表，见 SuperFormTableDef。
 *
 * 新增超级表单实例实体，表结构见
 * script/ddl/postgresql/migrations/V20261108_01__super_form_instance.sql。
 */
@Data
@Accessors(chain = true)
@TableName("super_form_instance")
public class SuperFormInstance implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID（雪花ID，Jackson 序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属超级表单配置ID（super_form_config.id） */
    private Long configId;

    /** 主表表单数据在 fe_frm_* 物理表中的业务键 */
    private String bizKey;

    /** 实例标题快照（取配置中的标题字段值，无值时回落为配置名称） */
    private String title;

    /** 状态（0正常 1停用） */
    private String status;

    /**
     * 负责人（用户 ID）。
     * <p>
     * 默认取创建人，可在实例上改。
     * 负责人与创建人一样有权编辑主表表单。
     */
    private String ownerId;

    /**
     * 协作人（用户 ID 逗号分隔）。
     * <p>
     * 协作人在各业务页签只能增删改查自己创建的数据，
     * 并且可以在评论区发言，但不能编辑主表表单。
     */
    private String collaboratorIds;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /**
     * 逻辑删除标志（0存在 1删除）
     * <p>
     * 与 SuperFormConfig 保持一致：不使用 @TableLogic——本项目的 MybatisPlusConfig 手动创建
     * SqlSessionFactory，全局 logic-delete-field 配置可能未被 MP 自动装配读取，
     * 改为在 Repository 层用 LambdaUpdateWrapper 显式处理逻辑删除。
     */
    private String delFlag;

    /** 聚合的 tab 业务记录（task/schedule/goal/info），仅在详情查询时装载 */
    @TableField(exist = false)
    private List<SuperFormInstanceRecord> records;

    /** 实例主表表单数据的业务键前缀：superform:{instanceId}（20261212 自应用服务收进，单一真源） */
    private static final String BIZ_KEY_PREFIX = "superform:";

    /** 业务键由实例ID派生：主表表单物理表与实例表两处必须一致 */
    public static String bizKeyOf(long instanceId) {
        return BIZ_KEY_PREFIX + instanceId;
    }

    /**
     * 创建缺省：状态/删除标志落 0，负责人默认创建人（配置指定了默认负责人才用它），
     * 协作人取配置名单。标题与 ID 由应用层解析后传入（标题依赖表单内容，ID 依赖雪花生成器）。
     */
    public SuperFormInstance initForCreate(long instanceId, Long configId, String title,
                                           String defaultOwner, String defaultCollaborator, String creatorId) {
        return setId(instanceId)
                .setConfigId(configId)
                .setBizKey(bizKeyOf(instanceId))
                .setTitle(title)
                .setStatus("0")
                .setOwnerId(StringUtils.isNotBlank(defaultOwner) ? defaultOwner.trim() : creatorId)
                .setCollaboratorIds(defaultCollaborator)
                .setCreateBy(creatorId)
                .setCreateTime(LocalDateTime.now())
                .setUpdateBy(creatorId)
                .setUpdateTime(LocalDateTime.now())
                .setDelFlag("0");
    }

    /** 实例的协作人集合（去空白、去空项、去重保序） */
    public Set<String> collaboratorIds() {
        return SuperFormIdRules.splitDistinctSet(collaboratorIds);
    }

    /** 详情页展示的协作人列表（与集合同口径，列表形态下发） */
    public List<String> collaboratorIdList() {
        return SuperFormIdRules.splitDistinct(collaboratorIds);
    }

    public boolean isCreator(String userId) {
        return userId != null && userId.equals(createBy);
    }

    public boolean isOwner(String userId) {
        return userId != null && userId.equals(ownerId);
    }

    public boolean isCollaborator(String userId) {
        return collaboratorIds().contains(userId);
    }

    /**
     * 当前用户对实例的权限八键（键序即前端消费顺序，不得调整）。
     * <p>
     * isShared 需要分享仓储查询，由应用层判定后传入；其余全是实例自身字段的纯判定。
     * 协作人但不是创建人/负责人时，页签数据只按「自己创建的」过滤。
     */
    public Map<String, Object> resolvePermissions(String userId, boolean shared) {
        boolean creator = isCreator(userId);
        boolean owner = isOwner(userId);
        boolean collaborator = isCollaborator(userId);
        boolean onlyOwnData = collaborator && !creator && !owner;
        Map<String, Object> result = new LinkedHashMap<>(8);
        result.put("isCreator", creator);
        result.put("isOwner", owner);
        result.put("isCollaborator", collaborator);
        result.put("isSharedTo", shared);
        result.put("canEdit", creator || owner);
        result.put("canComment", creator || owner || collaborator);
        result.put("canShare", creator || owner);
        result.put("onlyOwnData", onlyOwnData);
        return result;
    }

    /** 编辑主表表单的准入：仅创建人与负责人 */
    public void requireEditable(String userId, boolean shared) {
        if (!Boolean.TRUE.equals(resolvePermissions(userId, shared).get("canEdit"))) {
            throw new ServiceException("只有创建人或负责人可以编辑主表表单");
        }
    }

    /** 评论准入：创建人、负责人、协作人 */
    public void requireCommentable(String userId, boolean shared) {
        if (!Boolean.TRUE.equals(resolvePermissions(userId, shared).get("canComment"))) {
            throw new ServiceException("你没有该超级表单实例的评论权限");
        }
    }

    /** 分享 / 改成员的准入：仅创建人与负责人 */
    public void requireManageable(String userId, boolean shared) {
        if (!Boolean.TRUE.equals(resolvePermissions(userId, shared).get("canShare"))) {
            throw new ServiceException("只有创建人或负责人可以分享或修改协作人");
        }
    }

    /** 页签数据新增准入：创建人、负责人、协作人；被分享人只读不能塞数据 */
    public void requireRowCreatable(String userId, boolean shared) {
        Map<String, Object> permissions = resolvePermissions(userId, shared);
        if (!Boolean.TRUE.equals(permissions.get("canEdit"))
                && !Boolean.TRUE.equals(permissions.get("isCollaborator"))) {
            throw new ServiceException("你没有该超级表单实例的数据操作权限");
        }
    }

    /**
     * 页签数据修改/删除准入：创建人与负责人可改任意行；协作人只能改自己创建的行；
     * 其余角色一律拒绝。rowCreatorId 为目标行创建人，新增场景传 null。
     */
    public void requireRowWritable(String userId, boolean shared, String rowCreatorId) {
        Map<String, Object> permissions = resolvePermissions(userId, shared);
        if (Boolean.TRUE.equals(permissions.get("canEdit"))) {
            return;
        }
        if (Boolean.TRUE.equals(permissions.get("isCollaborator"))) {
            if (rowCreatorId != null && userId != null && userId.equals(rowCreatorId)) {
                return;
            }
            throw new ServiceException("协作人只能修改自己创建的数据");
        }
        throw new ServiceException("你没有该超级表单实例的数据操作权限");
    }

    /**
     * 调整负责人/协作人（patch 口径，校验新值而非旧值）：
     * 负责人空白不改、协作人名单 null 不改（空列表表示清空）。
     */
    public SuperFormInstance applyMembers(String newOwnerId, List<String> newCollaboratorIds, String updateBy) {
        if (StringUtils.isNotBlank(newOwnerId)) {
            setOwnerId(newOwnerId.trim());
        }
        if (newCollaboratorIds != null) {
            setCollaboratorIds(SuperFormIdRules.join(newCollaboratorIds));
        }
        return setUpdateBy(updateBy).setUpdateTime(LocalDateTime.now());
    }

    /** 主表表单编辑后的实例侧落数：标题重算快照 + 更新人/时间 */
    public SuperFormInstance applyMainFormUpdate(String newTitle, String updateBy) {
        return setTitle(newTitle).setUpdateBy(updateBy).setUpdateTime(LocalDateTime.now());
    }
}
