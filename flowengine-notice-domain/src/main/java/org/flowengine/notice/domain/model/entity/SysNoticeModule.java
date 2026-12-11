package org.flowengine.notice.domain.model.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 系统通知模块配置
 * type: 1模块分类 2功能分类
 * status: 0开启 1关闭
 * packupMode: 1独立显示 2收进系统
 * displayMode: 1数标 2点标
 * optionType: 1PC 2APP
 */
@Data
@Accessors(chain = true)
@TableName("fe_oa_notice_module")
public class SysNoticeModule implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String code;
    private String name;
    private String type;
    private Integer sortNo;
    private String status;
    private String packupMode;
    private String displayMode;
    private String ring;
    private String optionType;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;

    // --- 非持久化字段 ---
    private Long count;  // 未读数统计用

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public SysNoticeModule setCode(String code) {
        this.code = code;
        return this;
    }

    public SysNoticeModule setName(String name) {
        this.name = name;
        return this;
    }

    public SysNoticeModule setType(String type) {
        this.type = type;
        return this;
    }

    public SysNoticeModule setSortNo(Integer sortNo) {
        this.sortNo = sortNo;
        return this;
    }

    public SysNoticeModule setStatus(String status) {
        this.status = status;
        return this;
    }

    public SysNoticeModule setPackupMode(String packupMode) {
        this.packupMode = packupMode;
        return this;
    }

    public SysNoticeModule setDisplayMode(String displayMode) {
        this.displayMode = displayMode;
        return this;
    }

    public SysNoticeModule setRing(String ring) {
        this.ring = ring;
        return this;
    }

    public SysNoticeModule setOptionType(String optionType) {
        this.optionType = optionType;
        return this;
    }

    /** 20261212-chenweihua 新增缺省：32 位无横线 UUID + 创建审计；重名校验需仓储，留在应用层 */
    public void initForCreate(String userId) {
        this.id = UUID.randomUUID().toString().replace("-", "");
        this.createBy = userId;
        this.createTime = LocalDateTime.now();
        this.delFlag = "0";
    }

    /**
     * 用户配置覆盖副本：只复制展示十字段（不带审计/统计），
     * 四字段无条件覆盖——用户配置里是 null 也照盖，与旧应用层口径一致。
     */
    public SysNoticeModule withUserOverrides(SysNoticeOptions uo) {
        SysNoticeModule m = new SysNoticeModule();
        m.setId(this.id);
        m.setCode(this.code);
        m.setName(this.name);
        m.setType(this.type);
        m.setSortNo(this.sortNo);
        m.setStatus(this.status);
        m.setPackupMode(this.packupMode);
        m.setDisplayMode(this.displayMode);
        m.setRing(this.ring);
        m.setOptionType(this.optionType);
        m.setStatus(uo.getStatus());
        m.setPackupMode(uo.getPackupMode());
        m.setDisplayMode(uo.getDisplayMode());
        m.setRing(uo.getRing());
        return m;
    }

    /**
     * 系统模块列表叠加用户自定义配置：按 code 匹配，同码用户配置后者覆盖前者；
     * 未覆盖的模块返回原实例（调用方可能依赖引用相等），顺序跟随模块列表。
     */
    public static List<SysNoticeModule> mergeUserOptions(List<SysNoticeModule> modules,
                                                         List<SysNoticeOptions> userOpts) {
        Map<String, SysNoticeOptions> optMap = new HashMap<>();
        for (SysNoticeOptions opt : userOpts) {
            optMap.put(opt.getCode(), opt);
        }
        List<SysNoticeModule> result = new ArrayList<>();
        for (SysNoticeModule m : modules) {
            SysNoticeOptions uo = optMap.get(m.getCode());
            result.add(uo != null ? m.withUserOverrides(uo) : m);
        }
        return result;
    }
}
