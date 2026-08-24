package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 服务栏目实体（对应 PostgreSQL service_column 表）
 *
 * <p>2026-08-08 新增：原 /system/column/* 接口缺失，Spring 静态资源兜底返回
 * NoResourceFoundException。本实体用于支撑该路径下的 list / tree 接口。</p>
 *
 * <p>前端 add-business-setting.vue 的"信息栏目"下拉框依赖本表 id + name 字段，
 * service_column 已存在测试数据（政务服务/公共服务/生活服务/企业服务/特色服务）。</p>
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("service_column")
public class ColumnEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 栏目ID（PostgreSQL SEQUENCE 自增） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 栏目名称 */
    private String name;

    /** 所属模块ID */
    private Long moduleId;

    /** 排序号（升序） */
    private Integer sort;

    @TableLogic
    private String delFlag;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    // 显式 getter/setter（解决 JDK 25 下 Lombok @Data 生成的 getter 返回类型异常问题）
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Long getModuleId() { return moduleId; }
    public void setModuleId(Long moduleId) { this.moduleId = moduleId; }

    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }

    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }

    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
}