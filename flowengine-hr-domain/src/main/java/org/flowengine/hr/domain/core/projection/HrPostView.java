package org.flowengine.hr.domain.core.projection;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 岗位只读投影行（sys_post，人事侧不写岗位主数据）。
 * 20261117-chenweihua：B0 岗位资源只读；sys_post 实表没有 del_flag 列（勘察 information_schema），
 * 过滤只能按 status，不能照搬 hr_* 表的 del_flag 口径。
 * 前端 HrPost.levelId/requiredCertTypes 在 sys_post 无对应列，T6 起以恒 null 字段占位对齐契约
 * （演示态专属字段，主数据扩展待后续决策，b0-t6 需求已确认）。
 */
@Data
@Accessors(chain = true)
public class HrPostView implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** sys_post.post_id */
    // 20261117-chenweihua B4-T4：@JsonProperty 对齐 core.ts HrPost.id/code/name/sort 契约键（主数据投影列名出参别名）。
    @JsonProperty("id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long postId;

    /** 岗位归属部门 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /** 岗位编码 */
    @JsonProperty("code")
    private String postCode;

    /** 岗位名称 */
    @JsonProperty("name")
    private String postName;

    /** 岗位类别 */
    private String postCategory;

    /** 显示排序 */
    @JsonProperty("sort")
    private Integer postSort;

    /** 状态：0 正常 / 1 停用 */
    private String status;

    /** 备注 */
    private String remark;

    /**
     * 岗位职级要求（前端 HrPost.levelId）：演示态专属字段，sys_post 平台主数据不加列，
     * 投影恒返回 null —— 主数据扩展待后续决策（b0-t6 需求已确认）。
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long levelId;

    /**
     * 必备证照类型（前端 HrPost.requiredCertTypes）：同上，演示态专属字段，投影恒返回 null。
     */
    private List<String> requiredCertTypes;
}