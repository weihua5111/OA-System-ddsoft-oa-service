package org.flowengine.studio.domain.model.entity;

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

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Studio 项目（文档容器）
 * <p>
 * 对应数据库表 studio_project。一个项目对应一个可在编辑器中打开的文档，
 * 内含一至多个页面（studio_page）。
 *
 * 两条项目级约定必须遵守
 * 1. 主键是 19 位雪花 ID，JavaScript Number 最大安全整数仅 2^53-1（16 位），
 *    必须用 ToStringSerializer 序列化为字符串，否则前端拿到的 ID 末位会丢精度。
 * 2. delFlag 不使用 @TableLogic 注解 —— 本项目 MybatisPlusConfig 手动创建 SqlSessionFactory，
 *    全局 logic-delete-field 配置可能未被读取，@TableLogic 的行为不确定。
 *    改为在仓储层用 LambdaUpdateWrapper 显式处理逻辑删除，跨版本行为可控。
 *
 */
@Data
@Accessors(chain = true)
@TableName("studio_project")
public class StudioProject implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 融合口径下的唯一项目类型。设计 / 原型 / 白板已合并为一个工具，
     * 不再区分三种形态，建项统一落该值。
     */
    private static final String PROJECT_TYPE_DESIGN = "design";

    /** 主键ID（雪花ID，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 项目名称 */
    private String projectName;

    /**
     * 项目类型。设计 / 原型 / 白板已融合为一个工具，三种形态不再分开，
     * 统一以 design 落库；本列仅作展示口径，不做能力限制。
     */
    private String projectType;

    /** 项目描述 */
    private String description;

    /** 画布宽度（px） */
    private Integer canvasWidth;

    /** 画布高度（px） */
    private Integer canvasHeight;

    /** 封面图地址（列表缩略图） */
    private String coverUrl;

    /** 是否收藏：0否 1是 */
    private String starred;

    /** 状态：0正常 1停用 */
    private String status;

    /** 乐观锁版本号，每次保存自增，防止多标签页并发覆盖 */
    private Integer revision;

    /**
     * 项目级组件库 JSON：{ defs, sets, tokens }。
     * 与画布实例 ID 共用同一套前端字符串 id，避免雪花表与节点引用脱节。
     * 关系表 studio_component / token 仍供独立库面板与日后团队库使用。
     */
    private String libraryJson;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 逻辑删除标志（0存在 1删除） */
    private String delFlag;

    /**
     * 该项目的页面数，不落库，只在列表查询时回填。
     * <p>
     * 列表页卡片要显示「N 页」。原先前端对每一行再发一次
     * /project/{id}/pageCount，一页 24 张卡就是 25 个请求（实测单条 3～44ms，
     * 整批累计约 300ms 的 DB 往返）。改成列表查完一次 GROUP BY 把页数批量带回来，
     * 请求数降到 1。{@code exist = false} 保证它不参与 insert / update。
     */
    @TableField(exist = false)
    private Long pageCount;

    /**
     * 建项参数校验（原 StudioProjectApplicationService.validate，纯规则收进实体）。
     * 名称必填且 ≤ 200 字符；projectType 空值按 design 落库，其余取值一律拒绝。
     * 需要登录态 / 仓储的缺省填充（创建人、画布尺寸、首屏页面等）仍由应用层编排。
     */
    public void validateForCreate() {
        if (StringUtils.isBlank(projectName)) {
            throw new ServiceException("项目名称不能为空");
        }
        if (projectName.length() > 200) {
            throw new ServiceException("项目名称不能超过 200 个字符");
        }
        // 融合口径：三种形态合并为一个工具，projectType 不再三选一，空值按 design 落库，
        // 其余取值一律拒绝，避免旧的三形态分类借后门复活。
        if (StringUtils.isBlank(projectType)) {
            projectType = PROJECT_TYPE_DESIGN;
        }
        if (!PROJECT_TYPE_DESIGN.equals(projectType)) {
            throw new ServiceException("项目类型只能是 design（设计 / 原型 / 白板已融合为一个工具）");
        }
    }
}
