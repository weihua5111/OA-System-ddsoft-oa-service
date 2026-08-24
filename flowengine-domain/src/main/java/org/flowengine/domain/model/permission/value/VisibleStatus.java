package org.flowengine.domain.model.permission.value;

/**
 * 菜单可见状态值对象
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
public enum VisibleStatus {

    SHOW("0", "显示"),
    HIDE("1", "隐藏");

    private final String code;
    private final String name;

    VisibleStatus(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public String getCode() { return code; }
    public String getName() { return name; }

    public static VisibleStatus fromCode(String code) {
        if (code == null) return SHOW;
        for (VisibleStatus s : values()) {
            if (s.code.equals(code)) return s;
        }
        return SHOW;
    }
}
