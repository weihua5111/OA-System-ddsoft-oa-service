package org.flowengine.community.application.oa.dto;

/**
 * TaskMini 配置DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class TaskMiniConfigDTO {

    /** 编号 */
    private String id = "1";

    /** 界面模式 */
    private String uiType = "2";

    /** 功能设置-收起已完成 */
    private String funcCollFinish = "1";

    /** 功能设置-上/本/下周显示分页 */
    private String funcShowWpage = "0";

    /** 功能设置-区分上本下周 */
    private String funcDiffWeek = "1";

    /** 列表设置-显示状态 */
    private String listShowStatus = "1";

    /** 列表设置-显示搜索块 */
    private String listShowSearch = "0";

    /** 列表设置-显示完成时间 */
    private String listShowFdate = "1";

    /** 列表设置-显示截止时间 */
    private String listShowDeadline = "1";

    /** 列表设置-显示超时信息 */
    private String listShowOvertime = "1";

    /** 列表设置-显示分类 */
    private String listShowType = "0";

    /** 列表设置-显示紧急程度 */
    private String listShowEmergenry = "0";

    /** 列表设置-显示优先级 */
    private String listShowPriority = "0";

    /** 列表设置-显示标签 */
    private String listShowTag = "0";

    /** 列表设置-显示参与人 */
    private String listShowMember = "0";

    /** 列表设置-显示创建人 */
    private String listShowCreateBy = "0";

    /** 列表设置-显示创建时间 */
    private String listShowCreateDate = "0";

    /** 搜索设置-显示关键词 */
    private String searchShowKeyword = "1";

    /** 搜索设置-显示成员选择器 */
    private String searchShowTeamworker = "1";

    /** 搜索设置-显示日期 */
    private String searchShowDate = "1";

    /** 搜索设置-显示分类 */
    private String searchShowType = "1";

    /** 搜索设置-显示状态 */
    private String searchShowStatus = "1";

    /** 搜索设置-显示紧急程度 */
    private String searchShowEmergenry = "1";

    /** 搜索设置-显示优先级 */
    private String searchShowPriority = "0";

    /** 搜索设置-相关项目 */
    private String searchShowProject = "1";

    /** 搜索设置-周视图 */
    private String searchWeek = "1";

    /** 删除标记 */
    private String delFlag = "0";

    public TaskMiniConfigDTO() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUiType() {
        return uiType;
    }

    public void setUiType(String uiType) {
        this.uiType = uiType;
    }

    public String getFuncCollFinish() {
        return funcCollFinish;
    }

    public void setFuncCollFinish(String funcCollFinish) {
        this.funcCollFinish = funcCollFinish;
    }

    public String getFuncShowWpage() {
        return funcShowWpage;
    }

    public void setFuncShowWpage(String funcShowWpage) {
        this.funcShowWpage = funcShowWpage;
    }

    public String getFuncDiffWeek() {
        return funcDiffWeek;
    }

    public void setFuncDiffWeek(String funcDiffWeek) {
        this.funcDiffWeek = funcDiffWeek;
    }

    public String getListShowStatus() {
        return listShowStatus;
    }

    public void setListShowStatus(String listShowStatus) {
        this.listShowStatus = listShowStatus;
    }

    public String getListShowSearch() {
        return listShowSearch;
    }

    public void setListShowSearch(String listShowSearch) {
        this.listShowSearch = listShowSearch;
    }

    public String getListShowFdate() {
        return listShowFdate;
    }

    public void setListShowFdate(String listShowFdate) {
        this.listShowFdate = listShowFdate;
    }

    public String getListShowDeadline() {
        return listShowDeadline;
    }

    public void setListShowDeadline(String listShowDeadline) {
        this.listShowDeadline = listShowDeadline;
    }

    public String getListShowOvertime() {
        return listShowOvertime;
    }

    public void setListShowOvertime(String listShowOvertime) {
        this.listShowOvertime = listShowOvertime;
    }

    public String getListShowType() {
        return listShowType;
    }

    public void setListShowType(String listShowType) {
        this.listShowType = listShowType;
    }

    public String getListShowEmergenry() {
        return listShowEmergenry;
    }

    public void setListShowEmergenry(String listShowEmergenry) {
        this.listShowEmergenry = listShowEmergenry;
    }

    public String getListShowPriority() {
        return listShowPriority;
    }

    public void setListShowPriority(String listShowPriority) {
        this.listShowPriority = listShowPriority;
    }

    public String getListShowTag() {
        return listShowTag;
    }

    public void setListShowTag(String listShowTag) {
        this.listShowTag = listShowTag;
    }

    public String getListShowMember() {
        return listShowMember;
    }

    public void setListShowMember(String listShowMember) {
        this.listShowMember = listShowMember;
    }

    public String getListShowCreateBy() {
        return listShowCreateBy;
    }

    public void setListShowCreateBy(String listShowCreateBy) {
        this.listShowCreateBy = listShowCreateBy;
    }

    public String getListShowCreateDate() {
        return listShowCreateDate;
    }

    public void setListShowCreateDate(String listShowCreateDate) {
        this.listShowCreateDate = listShowCreateDate;
    }

    public String getSearchShowKeyword() {
        return searchShowKeyword;
    }

    public void setSearchShowKeyword(String searchShowKeyword) {
        this.searchShowKeyword = searchShowKeyword;
    }

    public String getSearchShowTeamworker() {
        return searchShowTeamworker;
    }

    public void setSearchShowTeamworker(String searchShowTeamworker) {
        this.searchShowTeamworker = searchShowTeamworker;
    }

    public String getSearchShowDate() {
        return searchShowDate;
    }

    public void setSearchShowDate(String searchShowDate) {
        this.searchShowDate = searchShowDate;
    }

    public String getSearchShowType() {
        return searchShowType;
    }

    public void setSearchShowType(String searchShowType) {
        this.searchShowType = searchShowType;
    }

    public String getSearchShowStatus() {
        return searchShowStatus;
    }

    public void setSearchShowStatus(String searchShowStatus) {
        this.searchShowStatus = searchShowStatus;
    }

    public String getSearchShowEmergenry() {
        return searchShowEmergenry;
    }

    public void setSearchShowEmergenry(String searchShowEmergenry) {
        this.searchShowEmergenry = searchShowEmergenry;
    }

    public String getSearchShowPriority() {
        return searchShowPriority;
    }

    public void setSearchShowPriority(String searchShowPriority) {
        this.searchShowPriority = searchShowPriority;
    }

    public String getSearchShowProject() {
        return searchShowProject;
    }

    public void setSearchShowProject(String searchShowProject) {
        this.searchShowProject = searchShowProject;
    }

    public String getSearchWeek() {
        return searchWeek;
    }

    public void setSearchWeek(String searchWeek) {
        this.searchWeek = searchWeek;
    }

    public String getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(String delFlag) {
        this.delFlag = delFlag;
    }
}
