package org.flowengine.pm.domain.model.config;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 项目类型配置模型（20261127-chenweihua）
 * <p>
 * 对应 pm_project_type.config_json / pm_project.config_json 的六份配置。
 * 建项时整块拷贝实例化并锁定 template_version，类型升级只影响新项目。
 * JSON 整块读写（text 列），不做逐字段关系化——配置是原子提交单元。
 */
@Data
public class PmConfigModel {

    private List<ItemType> itemTypes;
    /** key = 工作项类型 key */
    private Map<String, Workflow> workflow;
    private List<StageDef> stages;
    private Views views;
    private List<Role> roles;
    private Numbering numbering;
    private List<FieldDef> fields;
    private RiskThresholds riskThresholds;
    /** key = 状态 key，value = WIP 上限 */
    private Map<String, Integer> wip;

    @Data
    public static class ItemType {
        private String key;
        private String name;
        private Integer maxLevel;
    }

    @Data
    public static class Workflow {
        private List<Status> statuses;
        private List<Transition> transitions;
    }

    @Data
    public static class Status {
        private String key;
        private String name;
        /** todo/doing/done/closed 四类别，跨类型报表唯一口径 */
        private String category;
        private Integer sort;
    }

    @Data
    public static class Transition {
        private String from;
        private String to;
        private List<String> roles;
        /** 跃迁必填字段 key（含自定义字段） */
        private List<String> required;
    }

    @Data
    public static class StageDef {
        private String name;
        private List<String> checklist;
        private List<String> deliverables;
    }

    @Data
    public static class Views {
        private String defaultView;
        private List<String> available;
    }

    @Data
    public static class Role {
        private String code;
        private String name;
        /** 权限点；["*"] 通配 */
        private List<String> perms;
    }

    @Data
    public static class Numbering {
        private String typeCode;
    }

    @Data
    public static class FieldDef {
        private String key;
        private String name;
        /** text/number/date/select/multi-select/user */
        private String type;
        private Boolean required;
        private List<String> options;
        private String itemType;
    }

    @Data
    public static class RiskThresholds {
        private Integer red;
        private Integer yellow;
    }
}