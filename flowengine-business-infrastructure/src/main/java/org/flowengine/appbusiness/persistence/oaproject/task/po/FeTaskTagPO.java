package org.flowengine.appbusiness.persistence.oaproject.task.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.appbusiness.persistence.oa.menu.po.BaseEntityPO;

import java.io.Serializable;

/**
 * OA任务-标签关联 PO
 *
 * <p>解决 OaTaskPO.label 字段的 "标签1|标签2" 字符串拼接反模式。
 * 支持：
 * <ul>
 *   <li>标签全文检索（不再需要 LIKE '%xxx%'）</li>
 *   <li>标签级别的统计（每个标签关联多少任务）</li>
 *   <li>标签管理（增删改标签不影响任务主表）</li>
 *   <li>与旧 label 字段共存，兼容已有数据</li>
 * </ul>
 *
 * <p>与旧 label 字段的关系：
 * <ul>
 *   <li>写入：新增标签同时写新表 + 更新 label 字符串（双写，渐进迁移）</li>
 *   <li>读取：合并 tag 表和 label 字段，取 tag 表优先</li>
 *   <li>迁移：script/sql/fe_task_tag.sql 提供一次性迁移 SQL</li>
 * </ul>
 *
 * @author 陈伟华
 * @since JDK 25
 * @see <a href="script/sql/fe_task_tag.sql">fe_task_tag.sql</a>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_task_tag")
public class FeTaskTagPO extends BaseEntityPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 联合主键（自增） */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 任务ID（关联 fe_oa_task.id） */
    private Long taskId;

    /** 标签名称 */
    private String tagName;

    /** 租户ID */
    private Long tenantId;

    /** 联合唯一约束：同一任务不能重复添加同一标签 */
    @TableField(exist = false)
    private static final String CONSTRAINT_UK_TASK_TAG = "uk_task_tag";
}
